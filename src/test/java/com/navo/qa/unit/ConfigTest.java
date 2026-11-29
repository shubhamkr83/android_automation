package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertNull;
import static org.testng.Assert.assertThrows;
import static org.testng.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

import org.testng.annotations.Test;

import com.navo.qa.config.Config;
import com.navo.qa.config.Platform;

public class ConfigTest {

	private static Properties props(String... kv) {
		Properties p = new Properties();
		for (int i = 0; i < kv.length; i += 2) {
			p.setProperty(kv[i], kv[i + 1]);
		}
		return p;
	}

	@Test
	public void precedenceIsSystemThenEnvThenLocalThenDefaults() {
		Properties defaults = props("k", "default");
		Properties local = props("k", "local");
		Map<String, String> env = new HashMap<>();
		env.put("NAVO_K", "env");
		env.put("K", "unprefixed-must-be-ignored");
		Properties system = props("k", "system");

		assertEquals(new Config(defaults, local, env, system).value("k"), "system");
		assertEquals(new Config(defaults, local, env, new Properties()).value("k"), "env");
		assertEquals(new Config(defaults, local, new HashMap<>(), new Properties()).value("k"), "local");
		assertEquals(new Config(defaults, new Properties(), new HashMap<>(), new Properties()).value("k"), "default");
	}

	@Test
	public void envNameUpperCasesAndReplacesDots() {
		assertEquals(Config.envName("email.password"), "NAVO_EMAIL_PASSWORD");
		Map<String, String> env = new HashMap<>();
		env.put("NAVO_EMAIL_PASSWORD", "secret");
		assertEquals(new Config(new Properties(), new Properties(), env, new Properties()).value("email.password"),
				"secret");
	}

	@Test
	public void genericMachineVariablesDoNotLeakIn() {
		// Windows dev prompts often set PLATFORM=x64; it must not reach the 'platform' key.
		Map<String, String> env = new HashMap<>();
		env.put("PLATFORM", "x64");
		Config cfg = new Config(props("platform", "local"), new Properties(), env, new Properties());
		assertEquals(cfg.platform(), Platform.LOCAL);
	}

	@Test
	public void blankValuesFallThroughToLowerPriority() {
		Config cfg = new Config(props("k", "default"), props("k", "  "), new HashMap<>(), props("k", ""));
		assertEquals(cfg.value("k"), "default");
		assertNull(new Config(props("k", " "), new Properties(), new HashMap<>(), new Properties()).value("k"));
	}

	@Test
	public void requireNamesTheKeyAndEnvVarWhenMissing() {
		Config cfg = new Config(new Properties(), new Properties(), new HashMap<>(), new Properties());
		IllegalStateException e = expectThrows(() -> cfg.require("email.username"));
		assertTrue(e.getMessage().contains("email.username") && e.getMessage().contains("NAVO_EMAIL_USERNAME"),
				e.getMessage());
	}

	@Test
	public void typedAccessors() {
		Config cfg = new Config(props("n", "5", "b", "true", "l", " a, b ,,c ", "bad", "x", "platform", "BrowserStack"),
				new Properties(), new HashMap<>(), new Properties());
		assertEquals(cfg.getInt("n", 0), 5);
		assertEquals(cfg.getInt("missing", 7), 7);
		assertTrue(cfg.getBool("b", false));
		assertEquals(cfg.getList("l"), Arrays.asList("a", "b", "c"));
		assertThrows(IllegalStateException.class, () -> cfg.getInt("bad", 0));
		assertEquals(cfg.platform(), Platform.BROWSERSTACK);
	}

	@Test
	public void unknownPlatformFailsClearly() {
		assertThrows(IllegalStateException.class, () -> Platform.from("ios"));
	}

	@Test
	public void committedDefaultsContainNoCredentials() throws java.io.IOException {
		// Read the committed file itself, not Config.get(), so local overrides can't affect the result.
		Properties onlyDefaults = new Properties();
		try (java.io.InputStream in = getClass().getClassLoader().getResourceAsStream(Config.DEFAULTS_RESOURCE)) {
			onlyDefaults.load(in);
		}
		assertEquals(onlyDefaults.getProperty("app.package"), "com.sot.bizup.debug");
		for (String key : new String[] { "email.username", "email.password", "test.phone" }) {
			assertNull(onlyDefaults.getProperty(key), key + " must not be set in committed config.properties");
		}
	}

	@Test
	public void browserstackYmlContainsNoCredentials() throws java.io.IOException {
		java.nio.file.Path yml = java.nio.file.Paths.get("browserstack.yml");
		assertTrue(java.nio.file.Files.isRegularFile(yml), "browserstack.yml expected in project root");
		for (String line : java.nio.file.Files.readAllLines(yml, java.nio.charset.StandardCharsets.UTF_8)) {
			String t = line.trim();
			if (t.startsWith("#")) {
				continue;
			}
			assertTrue(!t.startsWith("userName:") && !t.startsWith("accessKey:"),
					"Credentials must come from BROWSERSTACK_USERNAME/BROWSERSTACK_ACCESS_KEY, found: " + t);
		}
	}

	private static IllegalStateException expectThrows(Runnable r) {
		try {
			r.run();
		} catch (IllegalStateException e) {
			return e;
		}
		throw new AssertionError("Expected IllegalStateException");
	}
}
