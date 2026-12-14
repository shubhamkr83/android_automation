package com.navo.qa.reporting;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.Stream;

import javax.mail.Authenticator;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.PasswordAuthentication;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeBodyPart;
import javax.mail.internet.MimeMessage;
import javax.mail.internet.MimeMultipart;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.navo.qa.config.Config;
import com.navo.qa.reporting.RunSummary.Outcome;
import com.navo.qa.reporting.RunSummary.Row;

/** Emails the run summary with the HTML report and latest log attached. Off unless {@code email.enabled=true}. */
public final class EmailReporter {

	private static final Logger log = LogManager.getLogger(EmailReporter.class);

	private EmailReporter() {
	}

	/** Never throws: reporting problems are logged and must not change the run's outcome. */
	public static void sendIfConfigured(String suiteName, RunSummary summary, Path report) {
		try {
			send(suiteName, summary, report);
		} catch (RuntimeException e) {
			log.error("Email report not sent: {}", e.toString());
		}
	}

	private static void send(String suiteName, RunSummary summary, Path report) {
		Config cfg = Config.get();
		if (!cfg.getBool("email.enabled", false)) {
			log.info("Email report disabled (email.enabled=false)");
			return;
		}
		if (cfg.getBool("email.only.on.failure", true) && !summary.hasProblems()) {
			log.info("All tests passed; email not sent (email.only.on.failure=true)");
			return;
		}
		List<String> recipients = cfg.getList("email.recipients");
		if (recipients.isEmpty()) {
			log.warn("email.enabled=true but email.recipients is empty; email not sent");
			return;
		}
		String user = cfg.require("email.username");
		String password = cfg.require("email.password");

		Properties props = new Properties();
		props.put("mail.smtp.host", cfg.get("email.smtp.host", "smtp.gmail.com"));
		props.put("mail.smtp.port", cfg.get("email.smtp.port", "587"));
		props.put("mail.smtp.auth", "true");
		props.put("mail.smtp.starttls.enable", "true");
		Session session = Session.getInstance(props, new Authenticator() {
			@Override
			protected PasswordAuthentication getPasswordAuthentication() {
				return new PasswordAuthentication(user, password);
			}
		});

		try {
			Message message = new MimeMessage(session);
			message.setFrom(new InternetAddress(user));
			message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(String.join(",", recipients)));
			message.setSubject(cfg.get("email.subject", "Test Execution Report") + " - " + statusWord(summary));

			Multipart multipart = new MimeMultipart();
			MimeBodyPart body = new MimeBodyPart();
			body.setContent(buildBody(suiteName, summary, cfg), "text/html; charset=utf-8");
			multipart.addBodyPart(body);
			for (Path file : attachments(report)) {
				MimeBodyPart part = new MimeBodyPart();
				part.attachFile(file.toFile());
				multipart.addBodyPart(part);
			}
			message.setContent(multipart);
			Transport.send(message);
			log.info("Email report sent to {}", recipients);
		} catch (MessagingException | IOException e) {
			// Reporting must not change the test outcome; log loudly instead.
			log.error("Failed to send email report: {}", e.toString());
		}
	}

	static String statusWord(RunSummary s) {
		if (!s.setupFailures().isEmpty()) {
			return "setup failed";
		}
		if (s.count(Outcome.FAILED) > 0) {
			return s.count(Outcome.FAILED) + " failed";
		}
		if (s.count(Outcome.SKIPPED) > 0) {
			return s.count(Outcome.SKIPPED) + " skipped";
		}
		if (s.count(Outcome.KNOWN_BUG) > 0) {
			return "passed except " + s.count(Outcome.KNOWN_BUG) + " known app bugs";
		}
		return "all passed";
	}

	static String buildBody(String suiteName, RunSummary s, Config cfg) {
		StringBuilder b = new StringBuilder();
		b.append("<html><body style='font-family:Arial,sans-serif'>");
		b.append("<h2>Test run: ").append(esc(suiteName)).append("</h2>");
		b.append("<p>Platform: <b>").append(cfg.platform()).append("</b> &nbsp; App: <b>")
				.append(esc(cfg.get("app.package", "-"))).append("</b></p>");
		b.append("<table border='1' cellpadding='6' cellspacing='0' style='border-collapse:collapse'>");
		b.append("<tr><td>Total</td><td><b>").append(s.total()).append("</b></td></tr>");
		b.append("<tr><td style='color:green'>Passed</td><td><b>").append(s.count(Outcome.PASSED)).append("</b></td></tr>");
		b.append("<tr><td style='color:red'>Failed</td><td><b>").append(s.count(Outcome.FAILED)).append("</b></td></tr>");
		b.append("<tr><td style='color:orange'>Skipped</td><td><b>").append(s.count(Outcome.SKIPPED)).append("</b></td></tr>");
		b.append("<tr><td style='color:purple'>Known app bugs</td><td><b>").append(s.count(Outcome.KNOWN_BUG))
				.append("</b></td></tr>");
		b.append("<tr><td style='color:#b7950b'>Passed on retry (flaky)</td><td><b>").append(s.passedOnRetry().size())
				.append("</b></td></tr>");
		b.append("<tr><td style='color:red'>Setup failures</td><td><b>").append(s.setupFailures().size())
				.append("</b></td></tr>");
		b.append("</table><br>");
		for (Row r : s.setupFailures()) {
			b.append("<p style='color:red'><b>Setup failed: ").append(esc(r.className)).append('.').append(esc(r.method))
					.append("</b>: ").append(esc(r.error == null ? "" : truncate(r.error, 500))).append("</p>");
		}

		b.append("<table border='1' cellpadding='6' cellspacing='0' style='border-collapse:collapse'>");
		b.append("<tr style='background:#2E86C1;color:white'><th>#</th><th>Class</th><th>Test</th><th>Description</th>"
				+ "<th>Status</th><th>Error</th></tr>");
		int i = 1;
		for (Row r : s.rows()) {
			String color = r.outcome == Outcome.FAILED ? "red"
					: r.outcome == Outcome.SKIPPED ? "orange" : r.outcome == Outcome.KNOWN_BUG ? "purple" : "green";
			b.append("<tr><td>").append(i++).append("</td><td>").append(esc(r.className)).append("</td><td><b>")
					.append(esc(r.method)).append("</b></td><td>").append(esc(r.description == null ? "" : r.description))
					.append("</td><td style='font-weight:bold;color:").append(color).append("'>").append(r.outcome)
					.append("</td><td>").append(esc(r.error == null ? "" : truncate(r.error, 300))).append("</td></tr>");
		}
		b.append("</table>");
		if (cfg.platform() == com.navo.qa.config.Platform.BROWSERSTACK) {
			String url = cfg.value("browserstack.dashboard.url");
			if (url != null) {
				b.append("<p>BrowserStack builds: <a href='").append(esc(url)).append("'>").append(esc(url)).append("</a></p>");
			}
		}
		b.append("<p>The HTML report and the run log are attached.</p></body></html>");
		return b.toString();
	}

	private static List<Path> attachments(Path report) throws IOException {
		List<Path> files = new ArrayList<>();
		if (report != null && Files.isRegularFile(report)) {
			files.add(report);
		}
		latestLog().ifPresent(files::add);
		return files;
	}

	private static Optional<Path> latestLog() throws IOException {
		Path dir = Paths.get("logs");
		if (!Files.isDirectory(dir)) {
			return Optional.empty();
		}
		try (Stream<Path> s = Files.list(dir)) {
			return s.filter(p -> p.getFileName().toString().endsWith(".log"))
					.max(Comparator.comparingLong(p -> p.toFile().lastModified()));
		}
	}

	private static String truncate(String s, int max) {
		return s.length() <= max ? s : s.substring(0, max) + "...";
	}

	static String esc(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "&#39;")
				.replace("\"", "&quot;");
	}
}
