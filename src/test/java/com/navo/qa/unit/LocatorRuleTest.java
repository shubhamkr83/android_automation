package com.navo.qa.unit;

import static org.testng.Assert.assertEquals;
import static org.testng.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.testng.annotations.Test;

/**
 * Enforces the README rule "locators live only in screens/": tests and flows call screens, they never build a
 * locator or look elements up themselves. Scans the sources, so it needs no device. Runs from the project root
 * (Maven's working directory).
 */
public class LocatorRuleTest {

	/** Code that builds a locator or queries the UI directly. */
	static final Pattern LOCATOR_USE = Pattern.compile(
			"\\bBy\\.|\\bAppiumBy\\b|\\.findElements?\\(|\\bUiSelector\\b|import org\\.openqa\\.selenium\\.By;");

	/** Folders where locators are not allowed (screens/ and core/ are where they belong). */
	private static final List<Path> GUARDED = List.of(Paths.get("src/test/java/com/navo/qa/tests"),
			Paths.get("src/main/java/com/navo/qa/flows"));

	static List<String> violations(Path file, List<String> lines) {
		List<String> out = new ArrayList<>();
		for (int i = 0; i < lines.size(); i++) {
			String code = lines.get(i).replaceAll("//.*", "").trim();
			if (code.startsWith("*") || code.startsWith("/*")) {
				continue; // javadoc / block comment line
			}
			if (LOCATOR_USE.matcher(code).find()) {
				out.add(file + ":" + (i + 1) + ": " + code);
			}
		}
		return out;
	}

	@Test
	public void testsAndFlowsHoldNoLocators() throws IOException {
		List<String> found = new ArrayList<>();
		int scanned = 0;
		for (Path dir : GUARDED) {
			assertTrue(Files.isDirectory(dir), dir.toAbsolutePath() + " exists (run from the project root)");
			try (Stream<Path> files = Files.walk(dir)) {
				for (Path f : (Iterable<Path>) files.filter(p -> p.toString().endsWith(".java"))::iterator) {
					scanned++;
					found.addAll(violations(f, Files.readAllLines(f, StandardCharsets.UTF_8)));
				}
			}
		}
		assertTrue(scanned > 10, "scanned " + scanned + " files");
		assertEquals(found, List.of(), "Locators belong in screens/ (README rules). Move these into a screen class");
	}

	@Test
	public void detectorCatchesLocatorsAndIgnoresComments() {
		Path f = Paths.get("Sample.java");
		assertEquals(violations(f, List.of(
				"driver.findElement(By.id(\"x\")).click();",
				"import org.openqa.selenium.By;",
				"AppiumBy.accessibilityId(\"a\")",
				"// By.id in a comment is fine",
				" * {@code By.id} in javadoc is fine",
				"cart.openCart();")).size(), 3);
	}
}
