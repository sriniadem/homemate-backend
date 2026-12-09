-- Retrieval chunks for property-aware RAG. 1536 dimensions is the proposed embedding contract.
-- Exact cosine search initially; add HNSW only after benchmarking filtered recall.

CREATE TABLE document_chunks (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    document_version_id uuid NOT NULL,
    chunk_index integer NOT NULL CHECK (chunk_index >= 0),
    page_number integer NOT NULL CHECK (page_number > 0),
    chunk_text text NOT NULL,
    embedding public.vector(1536) NOT NULL,
    embedding_model text NOT NULL,
    UNIQUE (property_id, id),
    UNIQUE (document_version_id, embedding_model, chunk_index),
    FOREIGN KEY (property_id, document_version_id) REFERENCES document_versions(property_id, id)
);

CREATE INDEX ix_document_chunks_property_model ON document_chunks (property_id, embedding_model);
