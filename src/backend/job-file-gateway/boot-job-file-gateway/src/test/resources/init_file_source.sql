INSERT INTO job_file_gateway.file_source
    (id, tenant_id, app_id, code, public, share_to_all_app, enable, last_modify_time)
VALUES
    (11, 'default', 1, 'own',      FALSE, FALSE, TRUE, 100),
    (12, 'default', 2, 'shared',   TRUE,  TRUE,  TRUE, 200),
    (13, 'default', 3, 'archived', TRUE,  TRUE,  TRUE, 300);

INSERT INTO job_file_gateway.file_source_share (file_source_id, app_id)
VALUES (11, 1), (12, 2), (13, 3);
