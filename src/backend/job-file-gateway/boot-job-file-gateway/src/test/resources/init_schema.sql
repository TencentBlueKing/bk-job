CREATE SCHEMA job_file_gateway;

CREATE TABLE job_file_gateway.file_source (
    id INT PRIMARY KEY,
    tenant_id VARCHAR(32) NOT NULL,
    app_id BIGINT NOT NULL,
    code VARCHAR(255) NOT NULL,
    alias VARCHAR(255),
    status TINYINT DEFAULT 0,
    type VARCHAR(255),
    endpoint_domain VARCHAR(255),
    custom_info TEXT,
    public BIT NOT NULL,
    share_to_all_app BIT NOT NULL,
    credential_id VARCHAR(255),
    file_prefix VARCHAR(255),
    worker_select_scope VARCHAR(255),
    worker_select_mode VARCHAR(255),
    worker_id BIGINT,
    enable BIT NOT NULL,
    creator VARCHAR(255),
    create_time BIGINT,
    last_modify_user VARCHAR(255),
    last_modify_time BIGINT,
    UNIQUE (app_id, code)
);

CREATE TABLE job_file_gateway.file_source_share (
    file_source_id INT NOT NULL,
    app_id BIGINT NOT NULL,
    PRIMARY KEY (file_source_id, app_id)
);
