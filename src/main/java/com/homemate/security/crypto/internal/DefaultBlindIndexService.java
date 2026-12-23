package com.homemate.security.crypto.internal;

import com.homemate.security.crypto.BlindIndexService;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * HMAC-SHA-256 over {@code purpose 0x1F value}; the separator cannot occur in a purpose identifier.
 */
class DefaultBlindIndexService implements BlindIndexService {

	private static final Pattern PURPOSE = Pattern.compile("[a-z][a-z0-9_]{0,62}");

	private final MacProvider macProvider;

	DefaultBlindIndexService(MacProvider macProvider) {
		this.macProvider = macProvider;
	}

	@Override
	public byte[] index(String purpose, String value) {
		if (purpose == null || !PURPOSE.matcher(purpose).matches()) {
			throw new IllegalArgumentException("purpose must be a lower-case identifier");
		}
		if (value == null) {
			throw new IllegalArgumentException("value must not be null");
		}
		byte[] p = purpose.getBytes(StandardCharsets.US_ASCII);
		byte[] v = value.getBytes(StandardCharsets.UTF_8);
		return macProvider.mac(ByteBuffer.allocate(p.length + 1 + v.length).put(p).put((byte) 0x1F).put(v).array());
	}
}
