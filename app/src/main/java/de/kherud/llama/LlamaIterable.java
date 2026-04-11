package de.kherud.llama;

import androidx.annotation.NonNull;

/**
 * An iterable used by {@link LlamaModel#generate(InferenceParameters)} that specifically returns a {@link LlamaIterator}.
 */
@FunctionalInterface
public interface LlamaIterable extends Iterable<LlamaOutput> {

    @NonNull
    @Override
    LlamaIterator iterator();

}
