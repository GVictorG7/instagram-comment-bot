package com.victor.instagramcommentbot;

import com.codeborne.selenide.Configuration;
import com.victor.instagramcommentbot.page.InstagramLoginPage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.openqa.selenium.edge.EdgeOptions;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Properties;
import java.util.Random;
import java.util.Set;

import static com.codeborne.selenide.Selenide.open;
import static com.codeborne.selenide.Selenide.sleep;

class InstagramTestBase {
  protected static final String INSTAGRAM_URL = "https://www.instagram.com/";
  private static final int MIN_EXTRA_WAIT = 500;
  private static final double EXTRA_WAIT_MEDIAN_RATIO = 0.25;
  private static final double EXTRA_WAIT_MAX_RATIO = 1.5;
  private static final double EXTRA_WAIT_SPREAD = 0.6;
  private static final int LONG_WAIT_BASE_VALUE = 7_000;
  protected static final int SHORT_WAIT_BASE_VALUE = 4_000;
  private final InstagramLoginPage instagramLoginPage = new InstagramLoginPage();
  private final Random random = new Random();
  protected final Properties properties = new Properties();

  @BeforeAll
  static void setUpAll() {
    Configuration.browserSize = "1920x1080";
  }

  @BeforeEach
  void setUp() {
    Configuration.browserCapabilities = new EdgeOptions().addArguments("--remote-allow-origins=*");
  }

  protected void instagramSetUp() throws IOException {
    if (properties.isEmpty()) {
      loadProperties();
    }
    open(INSTAGRAM_URL);
    login();
  }

  protected void loadProperties() throws IOException {
    try (InputStream inputStream = getClass().getResourceAsStream("/application.properties")) {
      if (inputStream == null) {
        throw new IllegalStateException(
            "src/test/resources/application.properties is missing: copy"
                + " application.properties.example to application.properties and fill it in");
      }
      properties.load(inputStream);
    }
  }

  private void login() {
    System.out.println("Logging in...");
    instagramLoginPage.declineOptionalCookiesButton.click();
    randomWait(SHORT_WAIT_BASE_VALUE);
    instagramLoginPage.usernameInput.sendKeys(properties.getProperty("instagram.username"));
    randomWait(SHORT_WAIT_BASE_VALUE);
    instagramLoginPage.passwordInput.sendKeys(properties.getProperty("instagram.password"));
    randomWait(SHORT_WAIT_BASE_VALUE);
    instagramLoginPage.loginButton.click();
    System.out.println("Logged in");
    randomWait(LONG_WAIT_BASE_VALUE);
  }

  /**
   * Waits at least {@code baseValue + 500} ms, plus a human-like random extra: usually a bit,
   * sometimes a lot. The extra follows a log-normal curve (median 25% of the base, capped at
   * 150%), so waits are irregular instead of evenly spread across a fixed range.
   */
  protected void randomWait(int baseValue) {
    sleep(baseValue + randomExtraWait(baseValue));
  }

  private long randomExtraWait(int baseValue) {
    double extra =
        baseValue
            * EXTRA_WAIT_MEDIAN_RATIO
            * Math.exp(random.nextGaussian() * EXTRA_WAIT_SPREAD);
    return MIN_EXTRA_WAIT + Math.round(Math.min(extra, baseValue * EXTRA_WAIT_MAX_RATIO));
  }

  /**
   * Waits a uniformly random time between the two bounds (inclusive), in milliseconds.
   *
   * @return how long it waited, in milliseconds
   */
  protected int randomWaitBetween(int minMillis, int maxMillis) {
    int waitMillis = randomIntBetween(minMillis, maxMillis);
    sleep(waitMillis);
    return waitMillis;
  }

  protected boolean randomChance(double probability) {
    return random.nextDouble() < probability;
  }

  protected int randomIntBetween(int min, int max) {
    return random.nextInt(min, max + 1);
  }

  /** A missing file counts as empty; any other read error stops the run. */
  protected Set<String> readAccountsFromFiles(Path filePath) {
    Set<String> accounts = new HashSet<>();
    if (!Files.exists(filePath)) {
      return accounts;
    }
    try (BufferedReader reader = Files.newBufferedReader(filePath)) {
      String line;
      while ((line = reader.readLine()) != null) {
        // handwritten files may have blank lines, stray spaces or a leading @
        String account = line.strip().replaceFirst("^@", "");
        if (!account.isEmpty()) {
          accounts.add(account);
        }
      }
    } catch (IOException ex) {
      throw new UncheckedIOException("Could not read accounts from " + filePath, ex);
    }
    return accounts;
  }
}
