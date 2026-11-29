package com.navo.qa.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * Framework configuration.
 *
 * <p>Each key is resolved in this order, first match wins:
 * <ol>
 *   <li>JVM system property ({@code -Dapp.package=...})</li>
 *   <li>Environment variable: {@code NAVO_} + the key upper-cased with dots replaced by underscores
 *       ({@code app.package} becomes {@code NAVO_APP_PACKAGE})</li>
 *   <li>{@code config.local.properties} in the project root (git-ignored, for local secrets)</li>
 *   <li>{@code config.properties} on the classpath (committed defaults, never secrets)</li>
 * </ol>
 */
public final class Config {

	public static final String DEFAULTS_RESOURCE = "config.properties";
	public static final String LOCAL_FILE = "config.local.properties";

	private static volatile Config instance;

	private final Properties defaults;
	private final Properties local;
	private final Map<String, String> env;
	private final Properties system;

	public Config(Properties defaults, Properties local, Map<String, String> env, Properties system) {
		this.defaults = defaults;
		this.local = local;
		this.env = env;
		this.system = system;
	}

	public static Config get() {
		if (instance == null) {
			synchronized (Config.class) {
				if (instance == null) {
					instance = new Config(loadClasspath(DEFAULTS_RESOURCE), loadFile(Paths.get(LOCAL_FILE)),
							System.getenv(), System.getProperties());
				}
			}
		}
		return instance;
	}

	/** Prefix for environment overrides, so generic machine variables (e.g. Windows' PLATFORM) never collide. */
	public static final String ENV_PREFIX = "NAVO_";

	public static String envName(String key) {
		return ENV_PREFIX + key.toUpperCase(Locale.ROOT).replace('.', '_').replace('-', '_');
	}

	/** Returns the value for {@code key}, or {@code null} when it is unset or blank everywhere. */
	public String value(String key) {
		String v = system.getProperty(key);
		if (isBlank(v)) {
			v = env.get(envName(key));
		}
		if (isBlank(v)) {
			v = local.getProperty(key);
		}
		if (isBlank(v)) {
			v = defaults.getProperty(key);
		}
		return isBlank(v) ? null : v.trim();
	}

	public String get(String key, String fallback) {
		String v = value(key);
		return v == null ? fallback : v;
	}

	public String require(String key) {
		String v = value(key);
		if (v == null) {
			throw new IllegalStateException("Missing required config '" + key + "'. Set -D" + key + ", env "
					+ envName(key) + ", or add it to " + LOCAL_FILE);
		}
		return v;
	}

	public int getInt(String key, int fallback) {
		String v = value(key);
		if (v == null) {
			return fallback;
		}
		try {
			return Integer.parseInt(v);
		} catch (NumberFormatException e) {
			throw new IllegalStateException("Config '" + key + "' must be an integer, got '" + v + "'", e);
		}
	}

	public boolean getBool(String key, boolean fallback) {
		String v = value(key);
		return v == null ? fallback : Boolean.parseBoolean(v);
	}

	public List<String> getList(String key) {
		String v = value(key);
		if (v == null) {
			return Collections.emptyList();
		}
		return Arrays.stream(v.split(",")).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toList());
	}

	// ---- Typed accessors for the keys the framework uses ----

	public Platform platform() {
		return Platform.from(get("platform", "local"));
	}

	public String appPackage() {
		return require("app.package");
	}

	private static boolean isBlank(String s) {
		return s == null || s.trim().isEmpty();
	}

	private static Properties loadClasspath(String resource) {
		Properties p = new Properties();
		try (InputStream in = Config.class.getClassLoader().getResourceAsStream(resource)) {
			if (in != null) {
				try (Reader r = new java.io.InputStreamReader(in, StandardCharsets.UTF_8)) {
					p.load(r);
				}
			}
		} catch (IOException e) {
			throw new IllegalStateException("Cannot read " + resource, e);
		}
		return p;
	}

	private static Properties loadFile(Path path) {
		Properties p = new Properties();
		if (Files.isRegularFile(path)) {
			try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				p.load(r);
			} catch (IOException e) {
				throw new IllegalStateException("Cannot read " + path.toAbsolutePath(), e);
			}
		}
		return p;
	}
}
