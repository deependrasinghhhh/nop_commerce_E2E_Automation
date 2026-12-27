package com.qa.nopcommerce.pages.admin;

import com.qa.nopcommerce.pages.BasePage;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Page Object representing nopCommerce Administration Dashboard (/admin).
 */
public class AdminDashboardPage extends BasePage {

    private final Locator dashboardHeader;
    private final Locator logoutLink;
    private final Locator catalogMenu;
    private final Locator salesMenu;
    private final Locator customersMenu;
    private final Locator statCards;

    public AdminDashboardPage(Page page) {
        super(page);
        this.dashboardHeader = page.locator("h1:has-text('Dashboard'), .content-header h1, h1.float-left");
        this.logoutLink = page.locator("a[href*='logout']");
        this.catalogMenu = page.locator(".nav-sidebar a:has-text('Catalog')").first();
        this.salesMenu = page.locator(".nav-sidebar a:has-text('Sales')").first();
        this.customersMenu = page.locator(".nav-sidebar a:has-text('Customers')").first();
        this.statCards = page.locator(".small-box");
    }

    public boolean isDashboardLoaded() {
        return waitForVisible(dashboardHeader) && getText(dashboardHeader).contains("Dashboard");
    }

    public int getStatisticsCardCount() {
        requireReady(waitForMinCount(statCards, 1), "statCards");
        var orders = statCards.filter(new Locator.FilterOptions().setHasText("Orders"));
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(orders.first().locator("h3"))
                .hasText(java.util.regex.Pattern.compile("[0-9,]+"));
        return getCount(statCards);
    }

    public void openCatalogMenu() {
        click(catalogMenu);
    }

    public void openSalesMenu() {
        click(salesMenu);
    }

    public void openCustomersMenu() {
        click(customersMenu);
    }

    public AdminLoginPage logout() {
        click(logoutLink);
        return new AdminLoginPage(page);
    }

    public boolean isHeaderVisible() {
        return waitForVisible(dashboardHeader);
    }
}
