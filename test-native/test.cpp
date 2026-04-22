#include "arg.h"
#include "common.h"
#include "llama.h"
#include "sampling.h"

#include <cstdio>
#include <string>
#include <vector>

static void test_load_and_generate(const char* model_path) {
    printf("=== Step 1: Parse params (mirrors loadModel JNI) ===\n");

    common_params params;
    const char* argv[] = {
        "test",
        "--model", model_path,
        "--ctx-size", "4096",
        "--gpu-layers", "0",
        "--threads", "4"
    };
    int argc = sizeof(argv) / sizeof(argv[0]);

    if (!common_params_parse(argc, const_cast<char**>(argv), params, LLAMA_EXAMPLE_COMPLETION)) {
        fprintf(stderr, "FAIL: common_params_parse failed\n");
        return;
    }
    printf("  params parsed OK: model=%s ctx=%d threads=%d\n",
           params.model.path.c_str(), params.n_ctx, params.cpuparams.n_threads);

    printf("=== Step 2: Load model + context (mirrors loadModel JNI) ===\n");

    auto init = common_init_from_params(params);
    llama_model* model = init->model();
    llama_context* ctx = init->context();

    if (!model || !ctx) {
        fprintf(stderr, "FAIL: model or context is null\n");
        return;
    }

    const llama_vocab* vocab = llama_model_get_vocab(model);
    printf("  model loaded OK\n");
    printf("  vocab size: %d\n", llama_vocab_n_tokens(vocab));
    printf("  ctx size: %d\n", llama_n_ctx(ctx));

    printf("=== Step 3: Tokenize prompt (mirrors requestCompletion JNI) ===\n");

    std::string prompt =
        "<|im_start|>system\nYou are a helpful assistant. Answer in JSON.<|im_end|>\n"
        "<|im_start|>user\nСкажи одно слово.<|im_end|>\n"
        "<|im_start|>assistant\n<think>\n</think>\n";

    std::vector<llama_token> tokens = common_tokenize(ctx, prompt, true, true);
    printf("  prompt tokenized: %zu tokens\n", tokens.size());

    if (tokens.empty()) {
        fprintf(stderr, "FAIL: tokenization produced 0 tokens\n");
        return;
    }

    printf("=== Step 4: Decode prompt in batches (mirrors requestCompletion JNI) ===\n");

    int n_batch = params.n_batch > 0 ? params.n_batch : 512;
    for (size_t i = 0; i < tokens.size(); i += n_batch) {
        int n_eval = std::min((int)(tokens.size() - i), n_batch);
        llama_batch batch = llama_batch_get_one(tokens.data() + i, n_eval);
        if (llama_decode(ctx, batch) != 0) {
            fprintf(stderr, "FAIL: llama_decode failed at offset %zu\n", i);
            return;
        }
    }
    printf("  prompt decoded OK\n");

    printf("=== Step 5: Init sampler (mirrors requestCompletion JNI) ===\n");

    common_params_sampling sparams;
    sparams.temp = 0.1f;
    sparams.seed = 42;

    struct common_sampler* sampler = common_sampler_init(model, sparams);
    if (!sampler) {
        fprintf(stderr, "FAIL: common_sampler_init returned null\n");
        return;
    }
    printf("  sampler created OK (temp=%.1f)\n", sparams.temp);

    printf("=== Step 6: Generate tokens (mirrors receiveCompletion loop) ===\n");

    int n_predict = 500;
    std::vector<std::string> stop_strings = {"<|im_end|>"};
    std::string accumulated;
    int n_generated = 0;

    for (int i = 0; i < n_predict; i++) {
        llama_token id = common_sampler_sample(sampler, ctx, -1);
        common_sampler_accept(sampler, id, true);

        if (llama_vocab_is_eog(vocab, id)) {
            printf("  [EOG at token %d]\n", i);
            break;
        }

        std::string piece = common_token_to_piece(ctx, id, true);
        accumulated += piece;
        n_generated++;

        bool stopped = false;
        for (const auto& stop : stop_strings) {
            auto pos = accumulated.find(stop);
            if (pos != std::string::npos) {
                accumulated = accumulated.substr(0, pos);
                printf("  [stop string '%s' detected at token %d]\n", stop.c_str(), i);
                stopped = true;
                break;
            }
        }

        if (stopped) break;

        llama_batch next = llama_batch_get_one(&id, 1);
        if (llama_decode(ctx, next) != 0) {
            fprintf(stderr, "FAIL: llama_decode failed during generation at token %d\n", i);
            break;
        }
    }

    printf("  generated %d tokens\n", n_generated);
    printf("  output: \"%s\"\n", accumulated.c_str());

    printf("=== Step 7: Tokenize/detokenize roundtrip (mirrors encode/decodeBytes JNI) ===\n");

    std::string test_text = "Привет мир";
    std::vector<llama_token> test_tokens = common_tokenize(ctx, test_text, false, false);
    printf("  tokenize \"%s\" -> %zu tokens:", test_text.c_str(), test_tokens.size());
    for (auto t : test_tokens) printf(" %d", t);
    printf("\n");

    std::string roundtrip;
    for (auto t : test_tokens) {
        roundtrip += common_token_to_piece(ctx, t, false);
    }
    printf("  detokenize -> \"%s\"\n", roundtrip.c_str());
    printf("  roundtrip %s\n", (roundtrip == test_text) ? "OK" : "MISMATCH");

    printf("=== Step 8: Cleanup (mirrors delete JNI) ===\n");

    common_sampler_free(sampler);
    printf("  sampler freed\n");
    printf("  model/context freed by common_init_result_ptr destructor\n");

    printf("\n=== ALL TESTS PASSED ===\n");
}

int main(int argc, char** argv) {
    if (argc < 2) {
        fprintf(stderr, "Usage: %s <model.gguf>\n", argv[0]);
        return 1;
    }

    llama_backend_init();
    test_load_and_generate(argv[1]);
    llama_backend_free();

    return 0;
}
