package com.qa.nopcommerce.pages.admin;

import com.qa.nopcommerce.pages.BasePage;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Page Object representing nopCommerce Administration Products List (/Admin/Product/List).
 */
public class AdminProductListPage extends BasePage {

    private final Locator productsGrid;
    private final Locator gridProcessingOverlay;
    private final Locator searchProductNameInput;
    private final Locator searchButton;

    public AdminProductListPage(Page page) {
        super(page);
        this.productsGrid = page.locator("table#products-grid");
        this.gridProcessingOverlay = page.locator("#products-grid_processing");
        this.searchProductNameInput = page.locator("#SearchProductName");
        this.searchButton = page.locator("#search-products");
    }

    public void waitForGrid() {
        requireReady(waitForVisible(productsGrid), "productsGrid");
        requireReady(waitForCondition(() -> gridProcessingOverlay.count() == 0 || !isVisible(gridProcessingOverlay), 15_000), "product grid refresh");
        waitForLoad();
    }

    public boolean isGridVisible() {
        return waitForVisible(productsGrid);
    }

    public void searchProduct(String productName) {
        fill(searchProductNameInput, productName);
        page.waitForResponse(response -> response.url().contains("/Product/ProductList")
                && response.request().method().equals("POST") && response.ok(), () -> click(searchButton));
        requireReady(waitForCondition(() -> gridProcessingOverlay.count() == 0 || !isVisible(gridProcessingOverlay), 15_000), "product grid refresh");
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(productsGrid.locator("tbody tr td").filter(new Locator.FilterOptions().setHasText(productName)).first()).isVisible();
    }

    public int getProductRowCount() {
        return productsGrid.locator("tbody tr:not(:has(.dataTables_empty))").count();
    }
}
