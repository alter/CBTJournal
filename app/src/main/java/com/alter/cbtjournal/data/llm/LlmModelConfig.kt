package com.alter.cbtjournal.data.llm

import android.os.Environment
import java.io.File

object LlmModelConfig {
    const val MODEL_NAME = "Qwen3.5-4B"
    const val MODEL_DISPLAY_NAME = "Qwen3.5-4B Q4_K_M"
    const val DOWNLOAD_URL = "https://huggingface.co/unsloth/Qwen3.5-4B-GGUF/resolve/main/Qwen3.5-4B-Q4_K_M.gguf"
    const val MODEL_SIZE_DISPLAY = "2.7 ГБ"
    const val MIN_VALID_FILE_SIZE = 100_000_000L

    val modelDir: File get() = File(Environment.getExternalStorageDirectory(), "CBTJournal/models/llm-model")
    val modelsBaseDir: File get() = File(Environment.getExternalStorageDirectory(), "CBTJournal/models")
}
