package com.qa.nopcommerce.pages.storefront;

import com.qa.nopcommerce.pages.BasePage;

import com.microsoft.playwright.Locator;
import com.microsoft.playwright.Page;

/**
 * Page Object representing nopCommerce One-Page Checkout (/checkout).
 */
public class CheckoutPage extends BasePage {

    // Guest checkout button (if not logged in)
    private final Locator checkoutAsGuestButton;

    // Billing step
    private final Locator billingFirstNameInput;
    private final Locator billingLastNameInput;
    private final Locator billingEmailInput;
    private final Locator billingCountryDropdown;
    private final Locator billingStateDropdown;
    private final Locator billingCityInput;
    private final Locator billingAddress1Input;
    private final Locator billingZipInput;
    private final Locator billingPhoneInput;
    private final Locator billingContinueButton;

    // Shipping step
    private final Locator shippingContinueButton;

    // Shipping method step
    private final Locator shippingMethodGroundRadio;
    private final Locator shippingMethodContinueButton;

    // Payment method step
    private final Locator paymentMethodCheckMoneyOrderRadio;
    private final Locator paymentMethodOptions;
    private final Locator paymentMethodContinueButton;

    // Payment info step
    private final Locator paymentInfoContinueButton;

    // Confirm order step
    private final Locator confirmOrderButton;

    public CheckoutPage(Page page) {
        super(page);
        this.checkoutAsGuestButton = page.locator("button.checkout-as-guest-button");

        this.billingFirstNameInput = page.locator("#BillingNewAddress_FirstName");
        this.billingLastNameInput = page.locator("#BillingNewAddress_LastName");
        this.billingEmailInput = page.locator("#BillingNewAddress_Email");
        this.billingCountryDropdown = page.locator("#BillingNewAddress_CountryId");
        this.billingStateDropdown = page.locator("#BillingNewAddress_StateProvinceId");
        this.billingCityInput = page.locator("#BillingNewAddress_City");
        this.billingAddress1Input = page.locator("#BillingNewAddress_Address1");
        this.billingZipInput = page.locator("#BillingNewAddress_ZipPostalCode");
        this.billingPhoneInput = page.locator("#BillingNewAddress_PhoneNumber");
        this.billingContinueButton = page.locator("#billing-buttons-container button.new-address-next-step-button");

        this.shippingContinueButton = page.locator("#shipping-buttons-container button.new-address-next-step-button");

        this.shippingMethodGroundRadio = page.locator("input[name=shippingoption][value^=Ground]");
        this.shippingMethodContinueButton = page.locator("#shipping-method-buttons-container button.shipping-method-next-step-button");

        this.paymentMethodCheckMoneyOrderRadio = page.locator("input[value='Payments.CheckMoneyOrder']");
        this.paymentMethodOptions = page.locator("input[name='paymentmethod']:enabled:visible");
        this.paymentMethodContinueButton = page.locator("#payment-method-buttons-container button.payment-method-next-step-button");

        this.paymentInfoContinueButton = page.locator("#payment-info-buttons-container button.payment-info-next-step-button");
        this.confirmOrderButton = page.locator("#confirm-order-buttons-container button.confirm-order-next-step-button");
    }

    public void clickCheckoutAsGuest() {
        boolean checkoutStateReady = waitForAnyVisible(checkoutAsGuestButton, billingCountryDropdown,
                page.locator("#billing-buttons-container"));
        if (!checkoutStateReady) {
            throw new IllegalStateException(
                    "Checkout did not render the guest checkout action or billing form");
        }
        if (isVisible(checkoutAsGuestButton)) {
            click(checkoutAsGuestButton);
        }
    }

    public boolean isBillingStepVisible() {
        return waitForAnyVisible(billingCountryDropdown, page.locator("#billing-buttons-container"));
    }

    public boolean isCheckoutStepVisible() {
        return waitForVisible(page.locator("#checkout-steps, .checkout-page"));
    }

    public void fillBillingAddress(String firstName, String lastName, String email, String country,
                                   String state, String city, String address1, String zip, String phone) {
        fill(billingFirstNameInput, firstName);
        fill(billingLastNameInput, lastName);
        fill(billingEmailInput, email);

        selectCountryIfChanged(billingCountryDropdown, country, false);
        selectExactStateOption(billingStateDropdown, "#BillingNewAddress_StateProvinceId", state);
        fill(billingCityInput, city);
        fill(billingAddress1Input, address1);
        fill(billingZipInput, zip);
        fill(billingPhoneInput, phone);
        click(billingContinueButton);
    }

    public void continueBilling() {
        click(billingContinueButton);
    }

    public void continueShipping() {
        if (isVisible(shippingContinueButton)) {
            click(shippingContinueButton);
        }
    }

    public void expectGroundShipping() {
        if (!waitForAnyVisible(shippingContinueButton, shippingMethodGroundRadio)) {
            throw new IllegalStateException("Billing did not advance: " + getBillingValidationMessages());
        }
        continueShipping();
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(shippingMethodGroundRadio).isEnabled();
        com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(shippingMethodGroundRadio).isVisible();
    }

    public void selectShippingMethodAndContinue() {
        if (!waitForVisible(shippingMethodGroundRadio, 15_000)) {
            throw new IllegalStateException("Shipping method step did not expose a selectable Ground option");
        }
        shippingMethodGroundRadio.check();
        click(shippingMethodContinueButton);
    }

    public void selectPaymentMethodAndContinue() {
        if (!waitForVisible(paymentMethodCheckMoneyOrderRadio, 15_000)) {
            throw new IllegalStateException("Check / Money Order payment radio button did not become visible");
        }
        paymentMethodCheckMoneyOrderRadio.check();
        click(paymentMethodContinueButton);
        if (!waitForVisible(paymentInfoContinueButton, 15_000)) {
            throw new IllegalStateException("Checkout did not advance to the payment information step");
        }
    }

    public boolean isPaymentMethodOptionVisible() {
        return waitForVisible(paymentMethodCheckMoneyOrderRadio) && paymentMethodCheckMoneyOrderRadio.isEnabled();
    }

    public int getPaymentMethodOptionCount() {
        return getCount(paymentMethodOptions);
    }

    public void continueToPaymentMethod() {
        boolean stepReady = waitForAnyVisible(15_000, shippingContinueButton,
                shippingMethodGroundRadio, paymentMethodCheckMoneyOrderRadio);
        if (!stepReady) {
            throw new IllegalStateException("Checkout did not advance from billing to a shipping or payment step. " +
                    "Visible billing validation messages: " + getBillingValidationMessages());
        }

        if (isVisible(shippingContinueButton)) {
            click(shippingContinueButton);
        }

        boolean nextStepReady = waitForAnyVisible(15_000, paymentMethodCheckMoneyOrderRadio,
                shippingMethodGroundRadio);
        if (!nextStepReady) {
            throw new IllegalStateException("Checkout did not expose a shipping method or payment method step");
        }
        if (isVisible(shippingMethodGroundRadio)) {
            selectShippingMethodAndContinue();
        }

        if (!waitForVisible(paymentMethodCheckMoneyOrderRadio, 15_000)) {
            throw new IllegalStateException("Payment method step did not expose Check / Money Order");
        }
    }

    private String getBillingValidationMessages() {
        return String.join("; ", page.locator(
                "#checkout-step-billing .field-validation-error:visible, " +
                        "#checkout-step-billing .validation-summary-errors:visible, " +
                        "#checkout-step-billing .message-error:visible").allInnerTexts());
    }

    public void continuePaymentInfo() {
        if (!waitForVisible(paymentInfoContinueButton, 15_000)) {
            throw new IllegalStateException("Payment information continue button did not become visible");
        }
        click(paymentInfoContinueButton);
        if (!waitForVisible(confirmOrderButton, 15_000)) {
            throw new IllegalStateException("Checkout did not advance to the confirm order step");
        }
    }

    public OrderSuccessPage confirmOrder() {
        if (!waitForVisible(confirmOrderButton, 15_000)) {
            throw new IllegalStateException("Confirm order button did not become visible");
        }
        click(confirmOrderButton);
        return new OrderSuccessPage(page);
    }
}
