package com.victor.instagramcommentbot.page;

import static com.codeborne.selenide.Selenide.$x;

import com.codeborne.selenide.SelenideElement;

public class InstagramPostPage {
  public final SelenideElement commentInput = $x("//textarea[@placeholder='Add a comment…']");
  public final SelenideElement postButton = $x("//div[@role='button' and normalize-space(.)='Post']");
}
