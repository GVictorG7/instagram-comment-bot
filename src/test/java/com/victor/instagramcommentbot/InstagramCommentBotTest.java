package com.victor.instagramcommentbot;

import static com.codeborne.selenide.Selenide.open;

import com.victor.instagramcommentbot.page.InstagramPostPage;
import com.victor.instagramcommentbot.utils.SetOperations;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class InstagramCommentBotTest extends InstagramTestBase {
  private static final int MIN_RATE_LIMIT_WAIT_MILLIS = 200_000;
  private static final int MAX_RATE_LIMIT_WAIT_MILLIS = 260_000;
  private static final int MAX_POST_RETRIES = 3;
  private static final String TAG_CHARACTER = "@";
  private static final int MIN_KEYSTROKE_MILLIS = 70;
  private static final int MAX_KEYSTROKE_MILLIS = 260;
  private static final double HESITATION_PROBABILITY = 0.1;
  private static final int MIN_HESITATION_MILLIS = 5_000;
  private static final int MAX_HESITATION_MILLIS = 20_000;
  private static final int MIN_COMMENTS_BETWEEN_BREAKS = 10;
  private static final int MAX_COMMENTS_BETWEEN_BREAKS = 20;
  private static final int MIN_BREAK_MILLIS = 60_000;
  private static final int MAX_BREAK_MILLIS = 240_000;
  private static final Path FRIENDS_FILE_PATH = Paths.get("src/test/resources/friends.txt");
  private static final Path BLACKLIST_FILE_PATH = Paths.get("src/test/resources/blacklist.txt");
  private static final Path ADDITIONS_FILE_PATH = Paths.get("src/test/resources/additions.txt");
  private static final String POSTED_FILE_DIRECTORY = "src/test/resources";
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
    Set<String> alreadyPosted = readAccountsFromFiles(postedFilePath);
    Set<String> remaining = SetOperations.difference(allAccounts, alreadyPosted);

    System.out.println("Accounts to tag in total: " + allAccounts.size());
    // count only posted accounts still on the list: blacklisted or unfollowed ones no longer matter
    System.out.println(
        "Already posted (from " + postedFilePath + "): "
            + (allAccounts.size() - remaining.size()));
    System.out.println("Remaining for this run: " + remaining.size());

    if (isDryRun()) {
      System.out.println(
          "DRY RUN - nothing will be posted. Would tag"
              + " (sorted here; real runs post in random order):");
      remaining.stream()
          .sorted()
          .forEach(account -> System.out.println("  " + TAG_CHARACTER + account));
      return;
    }

    instagramSetUp();
    navigateToTargetPost(postUrl);
    fillComments(remaining, postedFilePath, allAccounts.size());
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

  private Set<String> getAccountsToTag() {
    Set<String> friends = readAccountsFromFiles(FRIENDS_FILE_PATH);
    Set<String> additions = readAccountsFromFiles(ADDITIONS_FILE_PATH);
    Set<String> blacklisted = readAccountsFromFiles(BLACKLIST_FILE_PATH);
    Set<String> result = SetOperations.union(friends, additions);
    return SetOperations.difference(result, blacklisted);
  }

  private void navigateToTargetPost(String postUrl) {
    randomWait(SHORT_WAIT_BASE_VALUE);
    System.out.println("Navigating to the post link...");
    open(postUrl);
    randomWait(SHORT_WAIT_BASE_VALUE);
  }

  private void fillComments(Set<String> accountsToPost, Path postedFilePath, int totalAccounts) {
    List<String> accounts = new ArrayList<>(accountsToPost);
    Collections.shuffle(accounts);
    int postedBeforeThisRun = totalAccounts - accounts.size();
    int numberOfPostedComments = 0;
    int nextBreakAt = randomIntBetween(MIN_COMMENTS_BETWEEN_BREAKS, MAX_COMMENTS_BETWEEN_BREAKS);
    System.out.println("Starting posting comments...");
    for (String account : accounts) {
      postComment(account);
      markAsPosted(account, postedFilePath);
      numberOfPostedComments++;
      System.out.println(
          "Posted " + (postedBeforeThisRun + numberOfPostedComments) + "/" + totalAccounts);

      boolean moreToPost = numberOfPostedComments < accounts.size();
      if (moreToPost && numberOfPostedComments == nextBreakAt) {
        takeBreak();
        nextBreakAt +=
            randomIntBetween(MIN_COMMENTS_BETWEEN_BREAKS, MAX_COMMENTS_BETWEEN_BREAKS);
      }
    }
    System.out.println("Commenting finished!");
  }

  private void takeBreak() {
    System.out.println(
        "Taking a break of "
            + MIN_BREAK_MILLIS / 1000
            + "-"
            + MAX_BREAK_MILLIS / 1000
            + "s...");
    int breakMillis = randomWaitBetween(MIN_BREAK_MILLIS, MAX_BREAK_MILLIS);
    System.out.println("Break over after " + breakMillis / 1000 + "s");
  }

  /** Posts the comment and returns only once the input is empty, i.e. Instagram accepted it. */
  private void postComment(String account) {
    if (randomChance(HESITATION_PROBABILITY)) {
      randomWaitBetween(MIN_HESITATION_MILLIS, MAX_HESITATION_MILLIS);
    }
    typeLikeHuman(TAG_CHARACTER + account);
    System.out.println("Posting comment: " + instagramPostPage.commentInput.getValue());
    randomWait(SHORT_WAIT_BASE_VALUE);
    instagramPostPage.postButton.click();
    randomWait(SHORT_WAIT_BASE_VALUE);

    for (int retries = 0; !instagramPostPage.commentInput.getValue().isEmpty(); retries++) {
      if (retries == MAX_POST_RETRIES) {
        // likely an action block: more clicks make it worse; the posted file keeps progress
        throw new IllegalStateException(
            "Comment for " + account + " still not accepted after " + retries + " retries");
      }
      retryPostExistingComment();
    }
  }

  /** Types one character at a time with small irregular gaps, instead of pasting the text. */
  private void typeLikeHuman(String text) {
    for (char character : text.toCharArray()) {
      instagramPostPage.commentInput.sendKeys(String.valueOf(character));
      randomWaitBetween(MIN_KEYSTROKE_MILLIS, MAX_KEYSTROKE_MILLIS);
    }
  }

  private void retryPostExistingComment() {
    System.out.println(
        "commentInput is not empty, maybe there is comment timeout. Waiting "
            + MIN_RATE_LIMIT_WAIT_MILLIS / 1000
            + "-"
            + MAX_RATE_LIMIT_WAIT_MILLIS / 1000
            + "s...");
    randomWaitBetween(MIN_RATE_LIMIT_WAIT_MILLIS, MAX_RATE_LIMIT_WAIT_MILLIS);
    // a slow post can clear the box during the wait, and Instagram hides Post on an empty box
    if (instagramPostPage.commentInput.getValue().isEmpty()) {
      return;
    }
    instagramPostPage.postButton.click();
    randomWait(SHORT_WAIT_BASE_VALUE);
  }

  private void markAsPosted(String account, Path postedFilePath) {
    try (BufferedWriter writer =
        Files.newBufferedWriter(
            postedFilePath, StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
      writer.write(account);
      writer.newLine();
    } catch (IOException ex) {
      throw new IllegalStateException(
          "Could not record posted account " + account + " in " + postedFilePath, ex);
    }
  }
}
