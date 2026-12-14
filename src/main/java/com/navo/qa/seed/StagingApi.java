package com.navo.qa.seed;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.openqa.selenium.json.Json;
import org.testng.SkipException;

import com.navo.qa.config.Config;

/**
 * Seeds test data on the <b>staging</b> backend ({@code sapi.navofashion.in}, backend-api) for flows that need data
 * the UI cannot create (docs/flows.md "Needs fixture").
 *
 * <p><b>Staging only.</b> {@link #checkHost} refuses every other host, production ({@code api.navofashion.in})
 * included: seeded coupons and banners there would reach real customers. The debug APK under test must also point at
 * staging ({@code -PapiEnv=sapi}), or seeded data is invisible to it.
 *
 * <p>Needs {@code seed.internal.key} ({@code NAVO_SEED_INTERNAL_KEY}): backend-api's {@code INTERNAL_OPS_KEY} for
 * staging, sent as {@code x-internal-key}. Unset = {@link #fromConfig()} skips the calling test.
 */
public final class StagingApi {

	private static final Logger log = LogManager.getLogger(StagingApi.class);
	/** Hosts seeding may write to. Never add production. */
	static final Set<String> ALLOWED_HOSTS = Set.of("sapi.navofashion.in");
	static final String DEFAULT_URL = "https://sapi.navofashion.in/";
	static final String GRANTED_BY = "android-automation";

	private static final Json JSON = new Json();

	private final URI base;
	private final String internalKey;
	private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

	StagingApi(URI base, String internalKey) {
		this.base = checkHost(base);
		this.internalKey = internalKey;
	}

	/** From {@code seed.api.url} (default staging) and {@code seed.internal.key}; skips the test when the key is unset. */
	public static StagingApi fromConfig() {
		Config cfg = Config.get();
		String key = cfg.value("seed.internal.key");
		if (key == null) {
			throw new SkipException("Test data seeding not configured: set NAVO_SEED_INTERNAL_KEY (staging "
					+ "INTERNAL_OPS_KEY) and run against a staging APK (-PapiEnv=sapi)");
		}
		return new StagingApi(URI.create(cfg.get("seed.api.url", DEFAULT_URL)), key);
	}

	/** Refuses anything but https on an allowed staging host. */
	static URI checkHost(URI uri) {
		if (!"https".equals(uri.getScheme()) || uri.getHost() == null || !ALLOWED_HOSTS.contains(uri.getHost())) {
			throw new IllegalStateException("Seeding is staging-only; refusing " + uri + " (allowed: https on "
					+ ALLOWED_HOSTS + ")");
		}
		String s = uri.toString();
		return URI.create(s.endsWith("/") ? s : s + "/");
	}

	/**
	 * The staging user id of {@code phone10} (10 digits), via the same phone-only login the debug app uses. Creates
	 * the account on staging if it does not exist yet, exactly as the app's first login would.
	 */
	public String userId(String phone10) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("phoneNumber", "+91" + phone10);
		body.put("token", GRANTED_BY);
		Map<String, Object> res = post("api/auth/login", body, Map.of());
		return requireString(unwrap(res), "_id", "login response");
	}

	/**
	 * Grants {@code buyerId} a FLAT {@code amountRupees} SERVICE series coupon valid for {@code validityDays}, with no
	 * minimum order. Returns the coupon code. Each call grants a new coupon, hence the short validity.
	 */
	public String grantServiceCoupon(String buyerId, int amountRupees, int validityDays) {
		Map<String, Object> res = post("v1/internal-ops/series-coupons/grant",
				grantBody(buyerId, amountRupees, validityDays), Map.of("x-internal-key", internalKey));
		Map<String, Object> data = unwrap(res);
		Object code = data.get("code") != null ? data.get("code") : data.get("couponCode");
		log.info("Seeded a ₹{} SERVICE coupon {} for buyer {} on staging", amountRupees, code, buyerId);
		return code == null ? "" : code.toString();
	}

	static Map<String, Object> grantBody(String buyerId, int amountRupees, int validityDays) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("buyerId", buyerId);
		body.put("grantedBy", GRANTED_BY);
		body.put("couponType", "SERVICE");
		body.put("amountRupees", amountRupees);
		body.put("validityDays", validityDays);
		body.put("minOrderValueRupees", 0);
		return body;
	}

	/** backend-api wraps most responses as {@code {data: …}}; routing-controllers ones are bare. */
	@SuppressWarnings("unchecked")
	static Map<String, Object> unwrap(Map<String, Object> res) {
		Object data = res.get("data");
		return data instanceof Map ? (Map<String, Object>) data : res;
	}

	private static String requireString(Map<String, Object> m, String key, String what) {
		Object v = m.get(key);
		if (v == null || v.toString().isBlank()) {
			throw new IllegalStateException(what + " has no '" + key + "': " + m.keySet());
		}
		return v.toString();
	}

	private Map<String, Object> post(String path, Map<String, Object> body, Map<String, String> headers) {
		URI uri = base.resolve(path);
		HttpRequest.Builder req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(body)));
		headers.forEach(req::header);
		try {
			HttpResponse<String> res = http.send(req.build(), HttpResponse.BodyHandlers.ofString());
			if (res.statusCode() / 100 != 2) {
				// Body only, never the request: it may carry the internal key's effect but never the key itself.
				throw new IllegalStateException("Staging " + path + " returned HTTP " + res.statusCode() + ": "
						+ truncate(res.body(), 300));
			}
			return JSON.toType(res.body(), Json.MAP_TYPE);
		} catch (IOException e) {
			throw new IllegalStateException("Staging " + path + " failed: " + e, e);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted calling staging " + path, e);
		}
	}

	private static String truncate(String s, int max) {
		return s == null ? "" : s.length() <= max ? s : s.substring(0, max) + "...";
	}
}
