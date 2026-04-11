#include "jllama.h"

#include "arg.h"
#include "common.h"
#include "llama.h"
#include "sampling.h"
#include "json-schema-to-grammar.h"
#include "nlohmann/json.hpp"

#include <string>
#include <vector>
#include <mutex>

using json = nlohmann::ordered_json;

namespace {
JavaVM *g_vm = nullptr;

jclass c_llama_model = nullptr;
jclass c_llama_iterator = nullptr;
jclass c_output = nullptr;
jclass c_string = nullptr;
jclass c_hash_map = nullptr;
jclass c_llama_error = nullptr;
jclass c_log_level = nullptr;
jclass c_log_format = nullptr;
jclass c_error_oom = nullptr;
jclass c_biconsumer = nullptr;

jmethodID cc_output = nullptr;
jmethodID cc_hash_map = nullptr;
jmethodID m_get_bytes = nullptr;
jmethodID m_biconsumer_accept = nullptr;

jfieldID f_model_pointer = nullptr;
jfieldID f_task_id = nullptr;
jfieldID f_iter_has_next = nullptr;
jfieldID f_utf_8 = nullptr;
jfieldID f_log_level_debug = nullptr;
jfieldID f_log_level_info = nullptr;
jfieldID f_log_level_warn = nullptr;
jfieldID f_log_level_error = nullptr;
jfieldID f_log_format_json = nullptr;
jfieldID f_log_format_text = nullptr;

jobject o_utf_8 = nullptr;
jobject o_log_level_debug = nullptr;
jobject o_log_level_info = nullptr;
jobject o_log_level_warn = nullptr;
jobject o_log_level_error = nullptr;
jobject o_log_format_json = nullptr;
jobject o_log_format_text = nullptr;
jobject o_log_callback = nullptr;

struct jllama_state {
    common_init_result_ptr init;
    llama_model *model = nullptr;
    llama_context *ctx = nullptr;
    const llama_vocab *vocab = nullptr;
    common_params params;

    struct {
        common_sampler *sampler = nullptr;
        std::vector<std::string> stop_strings;
        int n_predict = 256;
        int n_generated = 0;
        bool prompt_processed = false;
        bool finished = false;
        std::string accumulated;
        std::vector<llama_token> prompt_tokens;
    } gen;

    int active_task_id = 0;
    int next_task_id = 1;
    std::mutex mtx;

    void reset_gen() {
        if (gen.sampler) {
            common_sampler_free(gen.sampler);
            gen.sampler = nullptr;
        }
        gen.stop_strings.clear();
        gen.n_predict = 256;
        gen.n_generated = 0;
        gen.prompt_processed = false;
        gen.finished = false;
        gen.accumulated.clear();
        gen.prompt_tokens.clear();
        active_task_id = 0;
    }
};

std::string parse_jstring(JNIEnv *env, jstring java_string) {
    auto *string_bytes = (jbyteArray)env->CallObjectMethod(java_string, m_get_bytes, o_utf_8);
    auto length = (size_t)env->GetArrayLength(string_bytes);
    jbyte *byte_elements = env->GetByteArrayElements(string_bytes, nullptr);
    std::string result((char *)byte_elements, length);
    env->ReleaseByteArrayElements(string_bytes, byte_elements, JNI_ABORT);
    env->DeleteLocalRef(string_bytes);
    return result;
}

jbyteArray parse_jbytes(JNIEnv *env, const std::string &string) {
    jsize length = string.size();
    jbyteArray bytes = env->NewByteArray(length);
    env->SetByteArrayRegion(bytes, 0, length, reinterpret_cast<const jbyte *>(string.c_str()));
    return bytes;
}

jllama_state *get_state(JNIEnv *env, jobject obj) {
    jlong ptr = env->GetLongField(obj, f_model_pointer);
    return reinterpret_cast<jllama_state *>(ptr);
}

jobject log_level_to_jobject(ggml_log_level level) {
    switch (level) {
    case GGML_LOG_LEVEL_ERROR: return o_log_level_error;
    case GGML_LOG_LEVEL_WARN:  return o_log_level_warn;
    case GGML_LOG_LEVEL_DEBUG: return o_log_level_debug;
    default:                   return o_log_level_info;
    }
}

JNIEnv *get_jni_env() {
    JNIEnv *env = nullptr;
    if (g_vm && g_vm->GetEnv(reinterpret_cast<void **>(&env), JNI_VERSION_1_6) == JNI_OK) {
        return env;
    }
    return nullptr;
}

std::function<void(ggml_log_level, const char *, void *)> log_callback;

void log_callback_trampoline(ggml_log_level level, const char *text, void *user_data) {
    if (log_callback) log_callback(level, text, user_data);
}
} // namespace

JNIEXPORT jint JNICALL JNI_OnLoad(JavaVM *vm, void *) {
    g_vm = vm;
    JNIEnv *env = nullptr;
    if (JNI_OK != vm->GetEnv((void **)&env, JNI_VERSION_1_6)) return JNI_ERR;

    c_llama_model = (jclass)env->NewGlobalRef(env->FindClass("de/kherud/llama/LlamaModel"));
    c_llama_iterator = (jclass)env->NewGlobalRef(env->FindClass("de/kherud/llama/LlamaIterator"));
    c_output = (jclass)env->NewGlobalRef(env->FindClass("de/kherud/llama/LlamaOutput"));
    c_string = (jclass)env->NewGlobalRef(env->FindClass("java/lang/String"));
    c_hash_map = (jclass)env->NewGlobalRef(env->FindClass("java/util/HashMap"));
    c_llama_error = (jclass)env->NewGlobalRef(env->FindClass("de/kherud/llama/LlamaException"));
    c_log_level = (jclass)env->NewGlobalRef(env->FindClass("de/kherud/llama/LogLevel"));
    c_log_format = (jclass)env->NewGlobalRef(env->FindClass("de/kherud/llama/args/LogFormat"));
    c_error_oom = (jclass)env->NewGlobalRef(env->FindClass("java/lang/OutOfMemoryError"));
    c_biconsumer = (jclass)env->NewGlobalRef(env->FindClass("java/util/function/BiConsumer"));

    cc_output = env->GetMethodID(c_output, "<init>", "([BLjava/util/Map;Z)V");
    cc_hash_map = env->GetMethodID(c_hash_map, "<init>", "()V");

    m_get_bytes = env->GetMethodID(c_string, "getBytes", "(Ljava/lang/String;)[B");
    m_biconsumer_accept = env->GetMethodID(c_biconsumer, "accept", "(Ljava/lang/Object;Ljava/lang/Object;)V");

    f_model_pointer = env->GetFieldID(c_llama_model, "ctx", "J");
    f_task_id = env->GetFieldID(c_llama_iterator, "taskId", "I");
    f_iter_has_next = env->GetFieldID(c_llama_iterator, "hasNext", "Z");

    auto c_standard_charsets = env->FindClass("java/nio/charset/StandardCharsets");
    f_utf_8 = env->GetStaticFieldID(c_standard_charsets, "UTF_8", "Ljava/nio/charset/Charset;");
    o_utf_8 = env->NewGlobalRef(env->NewStringUTF("UTF-8"));

    f_log_level_debug = env->GetStaticFieldID(c_log_level, "DEBUG", "Lde/kherud/llama/LogLevel;");
    f_log_level_info = env->GetStaticFieldID(c_log_level, "INFO", "Lde/kherud/llama/LogLevel;");
    f_log_level_warn = env->GetStaticFieldID(c_log_level, "WARN", "Lde/kherud/llama/LogLevel;");
    f_log_level_error = env->GetStaticFieldID(c_log_level, "ERROR", "Lde/kherud/llama/LogLevel;");
    f_log_format_json = env->GetStaticFieldID(c_log_format, "JSON", "Lde/kherud/llama/args/LogFormat;");
    f_log_format_text = env->GetStaticFieldID(c_log_format, "TEXT", "Lde/kherud/llama/args/LogFormat;");

    o_log_level_debug = env->NewGlobalRef(env->GetStaticObjectField(c_log_level, f_log_level_debug));
    o_log_level_info = env->NewGlobalRef(env->GetStaticObjectField(c_log_level, f_log_level_info));
    o_log_level_warn = env->NewGlobalRef(env->GetStaticObjectField(c_log_level, f_log_level_warn));
    o_log_level_error = env->NewGlobalRef(env->GetStaticObjectField(c_log_level, f_log_level_error));
    o_log_format_json = env->NewGlobalRef(env->GetStaticObjectField(c_log_format, f_log_format_json));
    o_log_format_text = env->NewGlobalRef(env->GetStaticObjectField(c_log_format, f_log_format_text));

    llama_backend_init();
    return JNI_VERSION_1_6;
}

JNIEXPORT void JNICALL JNI_OnUnload(JavaVM *vm, void *) {
    JNIEnv *env = nullptr;
    if (JNI_OK != vm->GetEnv((void **)&env, JNI_VERSION_1_6)) return;

    env->DeleteGlobalRef(c_llama_model);
    env->DeleteGlobalRef(c_llama_iterator);
    env->DeleteGlobalRef(c_output);
    env->DeleteGlobalRef(c_string);
    env->DeleteGlobalRef(c_hash_map);
    env->DeleteGlobalRef(c_llama_error);
    env->DeleteGlobalRef(c_log_level);
    env->DeleteGlobalRef(c_log_format);
    env->DeleteGlobalRef(c_error_oom);
    env->DeleteGlobalRef(c_biconsumer);
    env->DeleteGlobalRef(o_utf_8);
    env->DeleteGlobalRef(o_log_level_debug);
    env->DeleteGlobalRef(o_log_level_info);
    env->DeleteGlobalRef(o_log_level_warn);
    env->DeleteGlobalRef(o_log_level_error);
    env->DeleteGlobalRef(o_log_format_json);
    env->DeleteGlobalRef(o_log_format_text);
    if (o_log_callback) env->DeleteGlobalRef(o_log_callback);

    llama_backend_free();
}

JNIEXPORT void JNICALL Java_de_kherud_llama_LlamaModel_loadModel(JNIEnv *env, jobject obj, jobjectArray jparams) {
    common_params params;
    const jsize argc = env->GetArrayLength(jparams);
    auto argv = std::vector<char *>(argc);
    std::vector<std::string> argv_strings(argc);

    for (jsize i = 0; i < argc; i++) {
        auto js = (jstring)env->GetObjectArrayElement(jparams, i);
        const char *cs = env->GetStringUTFChars(js, nullptr);
        argv_strings[i] = cs;
        argv[i] = const_cast<char *>(argv_strings[i].c_str());
        env->ReleaseStringUTFChars(js, cs);
    }

    if (!common_params_parse(argc, argv.data(), params, LLAMA_EXAMPLE_COMPLETION)) {
        env->ThrowNew(c_llama_error, "failed to parse model parameters");
        return;
    }

    common_init();

    auto init = common_init_from_params(params);
    llama_model *model = init->model();
    llama_context *ctx = init->context();

    if (!model || !ctx) {
        env->ThrowNew(c_llama_error, "could not load model from given file path");
        return;
    }

    auto *state = new jllama_state();
    state->init = std::move(init);
    state->model = model;
    state->ctx = ctx;
    state->vocab = llama_model_get_vocab(model);
    state->params = params;

    env->SetLongField(obj, f_model_pointer, reinterpret_cast<jlong>(state));
}

JNIEXPORT jint JNICALL Java_de_kherud_llama_LlamaModel_requestCompletion(JNIEnv *env, jobject obj, jstring jparams) {
    auto *state = get_state(env, obj);
    if (!state) {
        env->ThrowNew(c_llama_error, "model not loaded");
        return 0;
    }

    std::lock_guard<std::mutex> lock(state->mtx);
    state->reset_gen();

    std::string params_str = parse_jstring(env, jparams);
    json data = json::parse(params_str, nullptr, false);
    if (data.is_discarded()) {
        env->ThrowNew(c_llama_error, "failed to parse inference parameters JSON");
        return 0;
    }

    std::string prompt = data.value("prompt", "");
    if (prompt.empty()) {
        env->ThrowNew(c_llama_error, "prompt is empty");
        return 0;
    }

    state->gen.n_predict = data.value("n_predict", 256);

    if (data.contains("stop") && data["stop"].is_array()) {
        for (const auto &s : data["stop"]) {
            if (s.is_string()) state->gen.stop_strings.push_back(s.get<std::string>());
        }
    }

    common_params_sampling sparams;
    sparams.temp = data.value("temperature", 0.8f);
    sparams.top_k = data.value("top_k", 40);
    sparams.top_p = data.value("top_p", 0.95f);
    sparams.min_p = data.value("min_p", 0.05f);
    sparams.penalty_repeat = data.value("repeat_penalty", 1.0f);
    if (data.contains("seed")) sparams.seed = data["seed"].get<int>();

    state->gen.prompt_tokens = common_tokenize(state->ctx, prompt, true, true);
    if (state->gen.prompt_tokens.empty()) {
        env->ThrowNew(c_llama_error, "tokenization produced 0 tokens");
        return 0;
    }

    llama_memory_clear(llama_get_memory(state->ctx), true);

    int n_batch = state->params.n_batch > 0 ? state->params.n_batch : 512;
    for (size_t i = 0; i < state->gen.prompt_tokens.size(); i += n_batch) {
        int n_eval = std::min((int)(state->gen.prompt_tokens.size() - i), n_batch);
        llama_batch batch = llama_batch_get_one(state->gen.prompt_tokens.data() + i, n_eval);
        if (llama_decode(state->ctx, batch) != 0) {
            env->ThrowNew(c_llama_error, "failed to decode prompt");
            return 0;
        }
    }

    state->gen.sampler = common_sampler_init(state->model, sparams);
    if (!state->gen.sampler) {
        env->ThrowNew(c_llama_error, "failed to init sampler");
        return 0;
    }

    state->gen.prompt_processed = true;
    state->active_task_id = state->next_task_id++;
    return state->active_task_id;
}

JNIEXPORT jobject JNICALL Java_de_kherud_llama_LlamaModel_receiveCompletion(JNIEnv *env, jobject obj, jint id_task) {
    auto *state = get_state(env, obj);
    if (!state || state->active_task_id != id_task || state->gen.finished) {
        jobject empty_map = env->NewObject(c_hash_map, cc_hash_map);
        jbyteArray empty_bytes = parse_jbytes(env, "");
        return env->NewObject(c_output, cc_output, empty_bytes, empty_map, (jboolean)true);
    }

    std::lock_guard<std::mutex> lock(state->mtx);

    llama_token id = common_sampler_sample(state->gen.sampler, state->ctx, -1);
    common_sampler_accept(state->gen.sampler, id, true);

    jobject empty_map = env->NewObject(c_hash_map, cc_hash_map);

    if (llama_vocab_is_eog(state->vocab, id)) {
        state->gen.finished = true;
        jbyteArray bytes = parse_jbytes(env, "");
        return env->NewObject(c_output, cc_output, bytes, empty_map, (jboolean)true);
    }

    std::string piece = common_token_to_piece(state->ctx, id, true);
    state->gen.accumulated += piece;
    state->gen.n_generated++;

    for (const auto &stop : state->gen.stop_strings) {
        auto pos = state->gen.accumulated.find(stop);
        if (pos != std::string::npos) {
            state->gen.finished = true;
            jbyteArray bytes = parse_jbytes(env, "");
            return env->NewObject(c_output, cc_output, bytes, empty_map, (jboolean)true);
        }
    }

    if (state->gen.n_generated >= state->gen.n_predict) {
        state->gen.finished = true;
        jbyteArray bytes = parse_jbytes(env, piece);
        return env->NewObject(c_output, cc_output, bytes, empty_map, (jboolean)true);
    }

    llama_batch next = llama_batch_get_one(&id, 1);
    if (llama_decode(state->ctx, next) != 0) {
        state->gen.finished = true;
        env->ThrowNew(c_llama_error, "failed to decode token during generation");
        return nullptr;
    }

    jbyteArray bytes = parse_jbytes(env, piece);
    return env->NewObject(c_output, cc_output, bytes, empty_map, (jboolean)false);
}

JNIEXPORT void JNICALL Java_de_kherud_llama_LlamaModel_cancelCompletion(JNIEnv *env, jobject obj, jint) {
    auto *state = get_state(env, obj);
    if (state) {
        std::lock_guard<std::mutex> lock(state->mtx);
        state->gen.finished = true;
    }
}

JNIEXPORT void JNICALL Java_de_kherud_llama_LlamaModel_releaseTask(JNIEnv *env, jobject obj, jint) {
    auto *state = get_state(env, obj);
    if (state) {
        std::lock_guard<std::mutex> lock(state->mtx);
        state->reset_gen();
    }
}

JNIEXPORT void JNICALL Java_de_kherud_llama_LlamaModel_delete(JNIEnv *env, jobject obj) {
    auto *state = get_state(env, obj);
    if (state) {
        state->reset_gen();
        delete state;
        env->SetLongField(obj, f_model_pointer, 0);
    }
}

JNIEXPORT jintArray JNICALL Java_de_kherud_llama_LlamaModel_encode(JNIEnv *env, jobject obj, jstring jprompt) {
    auto *state = get_state(env, obj);
    if (!state) {
        env->ThrowNew(c_llama_error, "model not loaded");
        return nullptr;
    }

    std::string prompt = parse_jstring(env, jprompt);
    std::vector<llama_token> tokens = common_tokenize(state->ctx, prompt, false, true);

    jintArray result = env->NewIntArray(tokens.size());
    if (!result) {
        env->ThrowNew(c_error_oom, "could not allocate token array");
        return nullptr;
    }
    env->SetIntArrayRegion(result, 0, tokens.size(), reinterpret_cast<const jint *>(tokens.data()));
    return result;
}

JNIEXPORT jbyteArray JNICALL Java_de_kherud_llama_LlamaModel_decodeBytes(JNIEnv *env, jobject obj, jintArray jtokens) {
    auto *state = get_state(env, obj);
    if (!state) {
        env->ThrowNew(c_llama_error, "model not loaded");
        return nullptr;
    }

    jsize length = env->GetArrayLength(jtokens);
    jint *elements = env->GetIntArrayElements(jtokens, nullptr);

    std::string text;
    for (jsize i = 0; i < length; i++) {
        text += common_token_to_piece(state->ctx, elements[i], false);
    }

    env->ReleaseIntArrayElements(jtokens, elements, JNI_ABORT);
    return parse_jbytes(env, text);
}

JNIEXPORT void JNICALL Java_de_kherud_llama_LlamaModel_setLogger(JNIEnv *env, jclass, jobject log_format, jobject jcallback) {
    if (o_log_callback) {
        env->DeleteGlobalRef(o_log_callback);
        o_log_callback = nullptr;
    }

    if (!jcallback) {
        log_callback = nullptr;
        llama_log_set(nullptr, nullptr);
    } else {
        o_log_callback = env->NewGlobalRef(jcallback);
        log_callback = [](ggml_log_level level, const char *text, void *) {
            JNIEnv *env = get_jni_env();
            if (!env) return;
            jstring message = env->NewStringUTF(text);
            jobject jlevel = log_level_to_jobject(level);
            env->CallVoidMethod(o_log_callback, m_biconsumer_accept, jlevel, message);
            env->DeleteLocalRef(message);
        };
        bool is_json = env->IsSameObject(log_format, o_log_format_json);
        if (!is_json) {
            llama_log_set(log_callback_trampoline, nullptr);
        }
    }
}

JNIEXPORT jbyteArray JNICALL Java_de_kherud_llama_LlamaModel_jsonSchemaToGrammarBytes(JNIEnv *env, jclass, jstring jschema) {
    std::string schema = parse_jstring(env, jschema);
    nlohmann::ordered_json schema_json = nlohmann::ordered_json::parse(schema, nullptr, false);
    if (schema_json.is_discarded()) {
        env->ThrowNew(c_llama_error, "invalid JSON schema");
        return nullptr;
    }
    std::string grammar = json_schema_to_grammar(schema_json);
    return parse_jbytes(env, grammar);
}

JNIEXPORT jfloatArray JNICALL Java_de_kherud_llama_LlamaModel_embed(JNIEnv *env, jobject, jstring) {
    env->ThrowNew(c_llama_error, "embedding not supported");
    return nullptr;
}

JNIEXPORT jobject JNICALL Java_de_kherud_llama_LlamaModel_rerank(JNIEnv *env, jobject, jstring, jobjectArray) {
    env->ThrowNew(c_llama_error, "reranking not supported");
    return nullptr;
}

JNIEXPORT jstring JNICALL Java_de_kherud_llama_LlamaModel_applyTemplate(JNIEnv *env, jobject, jstring) {
    env->ThrowNew(c_llama_error, "apply template not supported");
    return nullptr;
}
