package com.qa.nopcommerce.pages.admin;

import com.qa.nopcommerce.pages.BasePage;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Page Object representing nopCommerce Administration Orders List (/Admin/Order/List).
 */
public class AdminOrderListPage extends BasePage {

    private final Locator ordersGrid;

    public AdminOrderListPage(Page page) {
        super(page);
        this.ordersGrid = page.locator("table#orders-grid");
    }

    public void waitForGrid() {
        ordersGrid.waitFor();
    }

    public void verifyOrder(int id, String email) {
        waitForGrid();
        Locator row = ordersGrid.locator("tbody tr").filter(new Locator.FilterOptions().setHasText(email));
        var check = com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(row);
        check.hasCount(1);
        check.containsText("Pending");
        check.containsText("$3,600.00");
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(
                row.locator("a[href$='/Edit/" + id + "']")).isVisible();
    }

    public boolean isGridVisible() {
        return waitForVisible(ordersGrid);
    }

    public int getOrderRowCount() {
        return ordersGrid.locator("tbody tr").count();
    }
}
