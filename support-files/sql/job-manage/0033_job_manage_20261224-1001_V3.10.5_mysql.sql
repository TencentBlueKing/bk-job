USE job_manage;

SET NAMES utf8mb4;

ALTER TABLE application MODIFY COLUMN bk_supplier_account varchar(128) NULL DEFAULT NULL COMMENT '供应商账号，CMDB在多租户版本已废弃该字段';
