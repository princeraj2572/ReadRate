package com.readrate.account;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReaderService implements UserDetailsService {

	private final JdbcClient db;
	private final PasswordEncoder passwords;

	ReaderService(JdbcClient db, PasswordEncoder passwords) {
		this.db = db;
		this.passwords = passwords;
	}

	/** Every reader starts with a "Want to read" list. Throws DuplicateKeyException when the username is taken. */
	@Transactional
	public long create(String username, String password) {
		var key = new GeneratedKeyHolder();
		db.sql("INSERT INTO readers (username, password_hash) VALUES (?, ?)")
				.params(username, passwords.encode(password))
				.update(key);
		var id = key.getKey().longValue();
		db.sql("INSERT INTO reading_lists (reader_id, name, is_default) VALUES (?, 'Want to read', TRUE)").param(id).update();
		return id;
	}

	@Override
	public Reader loadUserByUsername(String username) {
		return db.sql("SELECT id, username, password_hash FROM readers WHERE username = ?")
				.param(username)
				.query(Reader.class)
				.optional()
				.orElseThrow(() -> new UsernameNotFoundException("No reader has this username"));
	}
}
