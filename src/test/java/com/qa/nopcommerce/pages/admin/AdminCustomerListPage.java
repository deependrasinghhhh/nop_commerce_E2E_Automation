package com.qa.nopcommerce.pages.admin;

import com.qa.nopcommerce.pages.BasePage;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Page Object representing nopCommerce Administration Customers List (/Admin/Customer/List).
 */
public class AdminCustomerListPage extends BasePage {

    private final Locator customersGrid;

    public AdminCustomerListPage(Page page) {
        super(page);
        this.customersGrid = page.locator("table#customers-grid");
    }

    public void waitForGrid() {
        customersGrid.waitFor();
    }

    public boolean isGridVisible() {
        return waitForVisible(customersGrid);
    }

    public int getCustomerRowCount() {
        return customersGrid.locator("tbody tr").count();
    }
}
