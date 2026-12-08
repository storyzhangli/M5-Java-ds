package com.zl.d55.knowledge.embedding;

import com.zl.d55.knowledge.embedding.EmbeddingModelDescriptor;

/**
 * Compatibility decision for writing a candidate model's vectors into an index.
 */
public record IndexCompatibility(
        boolean compatible,
        String reason,
        VectorIndexMetadata index,
        EmbeddingModelDescriptor candidate) {
}
