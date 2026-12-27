package com.qa.nopcommerce.pages.storefront;

import com.qa.nopcommerce.pages.BasePage;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Page Object representing nopCommerce Storefront Homepage.
 */
public class HomePage extends BasePage {

    private final Locator logo;
    private final Locator searchInput;
    private final Locator searchButton;
    private final Locator registerLink;
    private final Locator loginLink;
    private final Locator wishlistLink;
    private final Locator cartLink;
    private final Locator customerInfoLink;
    private final Locator logoutLink;
    private final Locator currencyDropdown;
    private final Locator topMenu;
    private final Locator featuredProductsGrid;

    public HomePage(Page page) {
        super(page);
        this.logo = page.locator(".header-logo");
        this.searchInput = page.locator("#small-searchterms");
        this.searchButton = page.locator("button.search-box-button");
        this.registerLink = page.locator("a.ico-register");
        this.loginLink = page.locator("a.ico-login");
        this.wishlistLink = page.locator("a.ico-wishlist");
        this.cartLink = page.locator("#topcartlink a");
        this.customerInfoLink = page.locator("a.ico-account");
        this.logoutLink = page.locator("a.ico-logout");
        this.currencyDropdown = page.locator("#customerCurrency");
        this.topMenu = page.locator(".top-menu.notmobile, .header-menu, .top-menu").first();
        this.featuredProductsGrid = page.locator(".product-grid.home-page-product-grid");
    }

    public boolean isLogoVisible() {
        return waitForVisible(logo);
    }

    public boolean isTopMenuVisible() {
        return waitForVisible(topMenu);
    }

    public boolean isSearchInputVisible() {
        return waitForVisible(searchInput);
    }

    public boolean isCartLinkVisible() {
        return waitForVisible(cartLink);
    }

    public void search(String keyword) {
        fill(searchInput, keyword);
        click(searchButton);
    }

    public RegisterPage clickRegister() {
        click(registerLink);
        return new RegisterPage(page);
    }

    public LoginPage clickLogin() {
        click(loginLink);
        return new LoginPage(page);
    }

    public CartPage clickCart() {
        click(cartLink);
        return new CartPage(page);
    }

    public WishlistPage clickWishlist() {
        click(wishlistLink);
        return new WishlistPage(page);
    }

    public CustomerInfoPage clickMyAccount() {
        click(customerInfoLink);
        return new CustomerInfoPage(page);
    }

    public void clickLogout() {
        click(logoutLink);
    }

    public boolean isCustomerLoggedIn() {
        return waitForAnyVisible(customerInfoLink, logoutLink);
    }

    public boolean isLoginLinkVisible() {
        return waitForVisible(loginLink);
    }

    public boolean isCategoryMenuVisible(String categorySlug) {
        Locator menu = page.locator(".header-menu, .top-menu");
        return waitForVisible(menu.locator(String.format("a[href*='/%s']", categorySlug)).first());
    }

    public CategoryPage navigateToCategory(String categoryName) {
        Locator catLink = topMenu.locator(String.format("a:has-text('%s')", categoryName)).first();
        click(catLink);
        return new CategoryPage(page);
    }

    public void selectCurrency(String currencyText) {
        currencyDropdown.selectOption(currencyText);
    }
}
