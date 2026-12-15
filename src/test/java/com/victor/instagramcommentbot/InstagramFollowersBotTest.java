package com.victor.instagramcommentbot;

import static com.codeborne.selenide.Selenide.Wait;
import static com.codeborne.selenide.Selenide.executeAsyncJavaScript;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.victor.instagramcommentbot.utils.SetOperations;
import org.junit.jupiter.api.Test;

class InstagramFollowersBotTest extends InstagramTestBase {
  private static final Path FOLLOWERS_FILE_PATH = Paths.get("src/test/resources/followers.txt");
  private static final Path FOLLOWING_FILE_PATH = Paths.get("src/test/resources/following.txt");
  private static final Path FRIENDS_FILE_PATH = Paths.get("src/test/resources/friends.txt");
  private static final int API_PAGE_WAIT_VALUE = 2_000;
  // shortcut: Instagram's public web app id, undocumented; update it if the API starts refusing requests
  private static final String INSTAGRAM_APP_ID = "936619743392459";

  @Test
  void instagramFollowersBotTest() throws IOException {
    Set<String> oldFollowers = readAccountsFromFiles(FOLLOWERS_FILE_PATH);
    Set<String> oldFollowing = readAccountsFromFiles(FOLLOWING_FILE_PATH);

    instagramSetUp();

    // Instagram sets this cookie to your account id once the login has really gone through
    String userId =
        Wait()
            .withTimeout(Duration.ofSeconds(60))
            .withMessage("not logged in: Instagram never set the ds_user_id cookie")
            .until(driver -> driver.manage().getCookieNamed("ds_user_id"))
            .getValue();

    System.out.println("Starting collecting Followers...");
    Set<String> followers = fetchAccounts(userId, "followers");
    System.out.println("Followers collected: " + followers.size());
    System.out.println("Starting collecting Following...");
    Set<String> following = fetchAccounts(userId, "following");
    System.out.println("Followings collected: " + following.size());

    // an empty reply would wipe the saved lists that the next run compares against
    if ((followers.isEmpty() && !oldFollowers.isEmpty())
        || (following.isEmpty() && !oldFollowing.isEmpty())) {
      throw new IllegalStateException("Instagram returned an empty list; keeping the saved files");
    }

    writeAccountsToFile(followers, FOLLOWERS_FILE_PATH);
    writeAccountsToFile(following, FOLLOWING_FILE_PATH);

    System.out.println("Followers lost: ");
    System.out.println(SetOperations.difference(oldFollowers, followers));

    System.out.println("New Followers :");
    System.out.println(SetOperations.difference(followers, oldFollowers));

    System.out.println("Followings removed: ");
    System.out.println(SetOperations.difference(oldFollowing, following));

    System.out.println("New Followings: ");
    System.out.println(SetOperations.difference(following, oldFollowing));

    System.out.println("Not following back: ");
    System.out.println(SetOperations.difference(following, followers));

    System.out.println("Fans: ");
    System.out.println(SetOperations.difference(followers, following));

    System.out.println("Friends: ");
    Set<String> friends = SetOperations.intersection(following, followers);
    System.out.println(friends);
    writeAccountsToFile(friends, FRIENDS_FILE_PATH);
  }

  /** Pages through Instagram's followers/following API, the same one the profile dialog uses. */
  private Set<String> fetchAccounts(String userId, String listType) {
    Set<String> accounts = new HashSet<>();
    String maxId = "";
    do {
      if (!maxId.isEmpty()) {
        randomWait(API_PAGE_WAIT_VALUE);
      }
      Map<?, ?> page =
          fetchJson(
              "/api/v1/friendships/" + userId + "/" + listType + "/?count=50"
                  + (maxId.isEmpty() ? "" : "&max_id=" + maxId));
      for (Object user : (List<?>) page.get("users")) {
        accounts.add(String.valueOf(((Map<?, ?>) user).get("username")));
      }
      Object next = page.get("next_max_id");
      maxId = next == null ? "" : String.valueOf(next);
    } while (!maxId.isEmpty());
    return accounts;
  }

  /** GETs an Instagram API path from inside the logged-in browser, so its session cookies apply. */
  private Map<?, ?> fetchJson(String path) {
    Object json =
        executeAsyncJavaScript(
            """
            const [path, appId, done] = arguments;
            fetch(path, {headers: {'X-IG-App-ID': appId}})
              .then(r => r.ok ? r.json()
                : r.text().then(t => ({error: r.status + ' ' + t.slice(0, 300)})))
              .then(done, e => done({error: String(e)}));
            """,
            path,
            INSTAGRAM_APP_ID);
    if (!(json instanceof Map<?, ?> map) || map.containsKey("error")) {
      // fail before writeAccountsToFile overwrites the saved lists with partial data
      throw new IllegalStateException("Instagram API call " + path + " failed: " + json);
    }
    return map;
  }

  private void writeAccountsToFile(Set<String> accounts, Path filePath) {
    try (BufferedWriter writer =
        Files.newBufferedWriter(
            filePath, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
      for (String account : accounts) {
        writer.write(account);
        writer.newLine();
      }
    } catch (IOException ex) {
      System.err.println("IOException occurred while writing accounts to files" + ex.getMessage());
    }
  }
}
