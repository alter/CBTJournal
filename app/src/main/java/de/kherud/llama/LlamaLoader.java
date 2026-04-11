package de.kherud.llama;

class LlamaLoader {

	private static volatile boolean loaded = false;

	static synchronized void initialize() throws UnsatisfiedLinkError {
		if (!loaded) {
			System.loadLibrary("jllama");
			loaded = true;
		}
	}
}
