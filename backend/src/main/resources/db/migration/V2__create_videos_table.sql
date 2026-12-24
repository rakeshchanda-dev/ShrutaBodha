CREATE TABLE videos(
    id                  UUID            PRIMARY KEY,
    original_filename   VARCHAR(512)    NOT NULL,
    content_type        VARCHAR(150)    NOT NULL,
    file_size_bytes     BIGINT          NOT NULL,
    storage_key         VARCHAR(1024)   NOT NULL,
    status              VARCHAR(30)     NOT NULL,
    error_message       TEXT,
    created_at          TIMESTAMPTZ     NOT NULL,
    updated_at          TIMESTAMPTZ     NOT NULL
);