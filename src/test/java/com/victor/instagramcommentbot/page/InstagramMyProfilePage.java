package com.victor.instagramcommentbot.page;

import com.codeborne.selenide.ElementsCollection;
import com.codeborne.selenide.SelenideElement;

import static com.codeborne.selenide.Selenide.$x;

public class InstagramMyProfilePage {
  public final SelenideElement followersSectionButton =
      $x("//span[contains(text(), ' followers')]");
  public final SelenideElement followersSectionPanel =
      $x("//div[contains(text(), 'Followers')]/../../../../../div[3]");
  public final ElementsCollection followerElementList = followersSectionPanel.$$("div");

  public final SelenideElement followingSectionButton =
      $x("//span[contains(text(), ' following')]");
  public final SelenideElement followingSectionPanel =
      $x("//div[contains(text(), 'Following')]/../../../../../div[3]");
  public final ElementsCollection followingElementList = followingSectionPanel.$$("div");
}
