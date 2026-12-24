CREATE TABLE readers (
	id            BIGINT PRIMARY KEY AUTO_INCREMENT,
	username      VARCHAR(20)  NOT NULL UNIQUE, -- the default collation ignores case, so Ana and ana are the same reader
	password_hash VARCHAR(100) NOT NULL,
	created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);
