CREATE DATABASE IF NOT EXISTS travel_journal_p0 CHARACTER SET utf8mb4 COLLATE utf8mb4_bin;
USE travel_journal_p0;

CREATE TABLE IF NOT EXISTS tj_profile (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_consent (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_trip (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_budget (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_expense (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_message (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_record (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_receipt (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_journal (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_task (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_material (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_batch (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_finding (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_draft (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_sample (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_track (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_publication (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_post (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_reaction (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_report (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_plan (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_poi (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY,
 owner_id VARCHAR(128) NOT NULL,
 entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL,
 body JSON NOT NULL,
 version INT GENERATED ALWAYS AS (JSON_UNQUOTE(JSON_EXTRACT(body,'$.version'))) STORED,
 deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id),
 KEY ix_trip(owner_id,trip_id,deleted,updated_at)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS tj_session (
 access_hash CHAR(64) PRIMARY KEY, refresh_hash CHAR(64) UNIQUE, account_id VARCHAR(128) NOT NULL,
 device VARCHAR(128) NOT NULL, identity_type VARCHAR(12) NOT NULL, expires BIGINT, refresh_expires BIGINT);
CREATE TABLE IF NOT EXISTS tj_idempotency (
 key_hash CHAR(64) PRIMARY KEY, fingerprint CHAR(64) NOT NULL, response JSON, expires BIGINT NOT NULL);
CREATE TABLE IF NOT EXISTS tj_account (
 account_id VARCHAR(128) PRIMARY KEY, phone VARCHAR(32) NOT NULL, created_at BIGINT NOT NULL,
 UNIQUE KEY uk_account_phone(phone)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS tj_challenge (
  challenge_id VARCHAR(128) PRIMARY KEY, phone VARCHAR(32) NOT NULL, purpose VARCHAR(24) NOT NULL,
  code_hash CHAR(64) NOT NULL, device VARCHAR(128) NOT NULL, expires BIGINT NOT NULL,
  consumed_at BIGINT, attempts INT NOT NULL DEFAULT 0, created_at BIGINT NOT NULL,
  KEY ix_challenge_phone(phone,purpose,created_at),
  KEY ix_challenge_device(device,purpose,created_at)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_command (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY, owner_id VARCHAR(128) NOT NULL, entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL, body JSON NOT NULL, deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id), KEY ix_trip(owner_id,trip_id,deleted)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS tj_upload (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY, owner_id VARCHAR(128) NOT NULL, entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL, body JSON NOT NULL, deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id), KEY ix_trip(owner_id,trip_id,deleted)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS tj_nav (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY, owner_id VARCHAR(128) NOT NULL, entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL, body JSON NOT NULL, deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id), KEY ix_trip(owner_id,trip_id,deleted)
) ENGINE=InnoDB;
CREATE TABLE IF NOT EXISTS tj_preview (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY, owner_id VARCHAR(128) NOT NULL, entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL, body JSON NOT NULL, deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  UNIQUE KEY uk_owner_entity(owner_id,entity_id), KEY ix_trip(owner_id,trip_id,deleted)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tj_account_deletion (
 seq BIGINT AUTO_INCREMENT PRIMARY KEY, owner_id VARCHAR(128) NOT NULL, entity_id VARCHAR(128) NOT NULL,
 trip_id VARCHAR(128) NOT NULL, body JSON NOT NULL, deleted BOOLEAN NOT NULL DEFAULT FALSE,
 updated_at TIMESTAMP(6) DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 UNIQUE KEY uk_owner_entity(owner_id,entity_id), KEY ix_trip(owner_id,trip_id,deleted)
) ENGINE=InnoDB;
