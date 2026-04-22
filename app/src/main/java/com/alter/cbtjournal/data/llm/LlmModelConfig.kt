package com.alter.cbtjournal.data.llm

import android.os.Environment
import java.io.File

object LlmModelConfig {
    const val MODEL_NAME = "Qwen2.5-1.5B"
    const val MODEL_DISPLAY_NAME = "Qwen2.5-1.5B-Instruct int8 (4k context)"
    const val DOWNLOAD_URL = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task"
    const val MODEL_FILENAME = "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task"
    const val MODEL_SIZE_DISPLAY = "1.7 ГБ"
    const val MIN_VALID_FILE_SIZE = 100_000_000L

    val modelDir: File get() = File(Environment.getExternalStorageDirectory(), "CBTJournal/models/llm-model")
    val modelsBaseDir: File get() = File(Environment.getExternalStorageDirectory(), "CBTJournal/models")
}
