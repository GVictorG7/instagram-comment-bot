package com.victor.instagramcommentbot;

import static com.codeborne.selenide.Selenide.open;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.victor.instagramcommentbot.page.InstagramPostPage;
import com.victor.instagramcommentbot.utils.SetOperations;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Set;
import org.junit.jupiter.api.Test;

class InstagramCommentBotTest extends InstagramTestBase {
  private static final int VERY_LONG_WAIT_BASE_VALUE = 200_000;
  private static final int EXPECTED_NUMBER_OF_POSTED_COMMENTS = 242;
  private static final String TAG_CHARACTER = "@";
  private static final Path FRIENDS_FILE_PATH = Paths.get("src/test/resources/friends.txt");
  private static final Path BLACKLIST_FILE_PATH = Paths.get("src/test/resources/blacklist.txt");
  private static final Path ADDITIONS_FILE_PATH = Paths.get("src/test/resources/additions.txt");
  private final InstagramPostPage instagramPostPage = new InstagramPostPage();

  @Test
  void instagramCommentBotTest() throws IOException {
    loadProperties();
    String postUrl = properties.getProperty("instagram.post", "").trim();
    if (postUrl.isEmpty()) {
      throw new IllegalStateException("instagram.post is not set in application.properties");
    }
    Path postedFilePath = postedFilePathFor(postUrl);

    Set<String> allAccounts = getAccountsToTag();
    Set<String> alreadyPosted = readPostedAccounts(postedFilePath);
    Set<String> remaining = SetOperations.difference(allAccounts, alreadyPosted);

    System.out.println("Accounts to tag in total: " + allAccounts.size());
    System.out.println("Already posted (from " + postedFilePath + "): " + alreadyPosted.size());
    System.out.println("Remaining for this run: " + remaining.size());

    if (isDryRun()) {
      System.out.println(
          "DRY RUN - nothing will be posted. Would tag (sorted here; real runs post in random order):");
      remaining.stream()
          .sorted()
          .forEach(account -> System.out.println("  " + TAG_CHARACTER + account));
      return;
    }

    instagramSetUp();
    navigateToTargetPost(postUrl);
    fillComments(remaining, postedFilePath);

    Set<String> notPosted =
        SetOperations.difference(allAccounts, readPostedAccounts(postedFilePath));
    assertEquals(Set.of(), notPosted, "Some accounts were not tagged");
  }

  private static boolean isDryRun() {
    return Boolean.getBoolean("dryRun");
  }

  /** One progress file per post, e.g. posted-C1a2B3c4.txt, so a new post starts fresh. */
  private static Path postedFilePathFor(String postUrl) {
    String withoutTrailingSlash = postUrl.replaceAll("[?#].*$", "").replaceAll("/+$", "");
    String postId = withoutTrailingSlash.substring(withoutTrailingSlash.lastIndexOf('/') + 1);
    String safePostId = postId.replaceAll("[^A-Za-z0-9_-]", "_");
    return Paths.get(POSTED_FILE_DIRECTORY, "posted-" + safePostId + ".txt");
  }

  private Set<String> readPostedAccounts(Path postedFilePath) {
    return Files.exists(postedFilePath) ? readAccountsFromFiles(postedFilePath) : new HashSet<>();
  }

  private Set<String> getAccountsToTag() {
    Set<String> friends = readAccountsFromFiles(FRIENDS_FILE_PATH);
    Set<String> additions = readAccountsFromFiles(ADDITIONS_FILE_PATH);
    Set<String> blacklisted = readAccountsFromFiles(BLACKLIST_FILE_PATH);
    Set<String> result = SetOperations.union(friends, additions);
    return SetOperations.difference(result, blacklisted);
  }

  private void navigateToTargetPost() {
    randomWait(SHORT_WAIT_BASE_VALUE);
    System.out.println("Navigating to the post link...");
    open(properties.getProperty("instagram.post"));
    randomWait(SHORT_WAIT_BASE_VALUE);
  }

  private int fillComments(Set<String> comments) {
    int numberOfPostedComments = 0;
    System.out.println("Starting posting comments...");
    for (String comment : comments) {
      postComment(comment);
      numberOfPostedComments++;
    }
    System.out.println("Commenting finished!");
    return numberOfPostedComments;
  }

  private void postComment(String commentLine) {
    while (!instagramPostPage.commentInput.getText().isEmpty()) {
      retryPostExistingComment();
    }

    String commentToPost = TAG_CHARACTER + commentLine;
    instagramPostPage.commentInput.sendKeys(commentToPost);
    System.out.println("Posting comment: " + instagramPostPage.commentInput.getText());
    randomWait(SHORT_WAIT_BASE_VALUE);
    instagramPostPage.postButton.click();
    randomWait(SHORT_WAIT_BASE_VALUE);
  }

  private void retryPostExistingComment() {
    System.out.println(
        "commentInput is not empty, maybe there is comment timeout. Waiting for "
            + VERY_LONG_WAIT_BASE_VALUE
            + "ms");
    randomWait(VERY_LONG_WAIT_BASE_VALUE);
    instagramPostPage.postButton.click();
    randomWait(SHORT_WAIT_BASE_VALUE);
  }
}
