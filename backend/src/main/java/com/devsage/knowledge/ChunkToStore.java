package com.devsage.knowledge;

/** A chunk ready to be written to the knowledge base, with its embedding. */
public record ChunkToStore(int chunkIndex, Integer pageNumber, String content, float[] embedding) {}
