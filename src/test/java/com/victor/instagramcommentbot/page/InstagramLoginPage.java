package com.victor.instagramcommentbot.page;

import static com.codeborne.selenide.Selenide.$x;

import com.codeborne.selenide.SelenideElement;

public class InstagramLoginPage {
  public final SelenideElement declineOptionalCookiesButton =
      $x("//button[contains(text(), 'Decline optional cookies')]");
  public final SelenideElement usernameInput = $x("//input[@name='email']");
  public final SelenideElement passwordInput = $x("//input[@name='pass']");
  public final SelenideElement loginButton = $x("//div[@role='button' and @aria-label='Log In']");
  public final SelenideElement notSaveLoginInfo = $x("//div[contains(text(), 'Not now')]");
}
