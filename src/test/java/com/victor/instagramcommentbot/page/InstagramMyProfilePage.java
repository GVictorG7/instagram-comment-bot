package com.victor.instagramcommentbot.page;

import static com.codeborne.selenide.Condition.visible;
import static com.codeborne.selenide.Selenide.$$x;
import static com.codeborne.selenide.Selenide.$x;

import com.codeborne.selenide.SelenideElement;

public class InstagramMyProfilePage {
  public final SelenideElement followersSectionButton =
      $x("//span[contains(text(), ' followers')]");
  public final SelenideElement followingSectionButton =
      $x("//span[contains(text(), ' following')]");

  /** The Followers or Following popup, whichever is open. */
  public final SelenideElement accountsDialog = $$x("//div[@role='dialog']").findBy(visible);
}
