package com.navo.qa.seed;

import java.net.URI;
import java.util.Map;

/** Test-only bridge to {@link StagingApi}'s package-private helpers for the unit suite. */
public final class StagingApiAccess {
	private StagingApiAccess() {}

	public static URI checkHost(URI uri) {
		return StagingApi.checkHost(uri);
	}

	public static StagingApi create(String url, String key) {
		return new StagingApi(URI.create(url), key);
	}

	public static Map<String, Object> grantBody(String buyerId, int amount, int days) {
		return StagingApi.grantBody(buyerId, amount, days);
	}

	public static Map<String, Object> unwrap(Map<String, Object> res) {
		return StagingApi.unwrap(res);
	}
}
