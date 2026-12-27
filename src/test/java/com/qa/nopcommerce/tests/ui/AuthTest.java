package com.qa.nopcommerce.tests.ui;

import com.qa.nopcommerce.annotation.TestCase;
import com.qa.nopcommerce.base.StoreTest;
import com.qa.nopcommerce.database.DatabaseManager;
import com.qa.nopcommerce.pages.storefront.HomePage;
import com.qa.nopcommerce.pages.storefront.LoginPage;
import com.qa.nopcommerce.pages.storefront.RegisterPage;
import io.qameta.allure.Description;
import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Severity;
import io.qameta.allure.SeverityLevel;
import org.testng.Assert;
import org.testng.annotations.Test;

import java.util.UUID;

@Epic("Storefront Core")
@Feature("Authentication & Account Lifecycle")
public class AuthTest extends StoreTest {

    @Test(groups = {"ui", "auth", "smoke"})
    @TestCase(value = "TC-AUTH-001", requirementId = "REQ-AUTH-001")
    @Severity(SeverityLevel.BLOCKER)
    @Description("Verify valid customer registration with all mandatory fields completed")
    public void testValidCustomerRegistration() {
        withCustomer(customer -> Assert.assertTrue(DatabaseManager.customerExists(customer.email())));
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-002", requirementId = "REQ-AUTH-002")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify registration form field validation when mandatory fields are omitted")
    public void testRegistrationMandatoryFieldValidation() {
        navigateTo("/register");
        RegisterPage registerPage = new RegisterPage(getPage());

        registerPage.clickRegisterButton();

        Assert.assertTrue(registerPage.isFirstNameErrorVisible(), "Expected FirstName error");
        Assert.assertTrue(registerPage.isLastNameErrorVisible(), "Expected LastName error");
        Assert.assertTrue(registerPage.isEmailErrorVisible(), "Expected Email error");
        Assert.assertTrue(registerPage.isPasswordOrConfirmErrorVisible(), "Expected Password or ConfirmPassword error");
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-005", requirementId = "REQ-AUTH-002")
    @Severity(SeverityLevel.NORMAL)
    @Description("Verify registration with malformed email format triggers inline error")
    public void testRegistrationMalformedEmailValidation() {
        navigateTo("/register");
        RegisterPage registerPage = new RegisterPage(getPage());

        String dynamicPassword = "QaAuth@" + UUID.randomUUID().toString().substring(0, 8);
        registerPage.fillRegistrationForm("Alex", "QA Tester", "invalid-email-format", "QA Corp", dynamicPassword, dynamicPassword);
        registerPage.clickRegisterButton();

        Assert.assertTrue(registerPage.isEmailErrorVisible(), "Expected Email format error");
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-006", requirementId = "REQ-AUTH-003")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify registration with an already-registered email is rejected cleanly")
    public void testRegistrationDuplicateEmailRejected() {
        String existingEmail = DatabaseManager.newCustomerEmail(false);
        String dynamicPassword = "QaAuth@" + UUID.randomUUID().toString().substring(0, 8);
        runWithCleanup("duplicate email registration " + existingEmail, () -> {
            navigateTo("/register");
            RegisterPage registerPage = new RegisterPage(getPage());
            registerPage.selectGender("male");
            registerPage.fillRegistrationForm(
                    "Alex", "QA Tester", existingEmail, "QA Corp", dynamicPassword, dynamicPassword);
            registerPage.clickRegisterButton();
            Assert.assertTrue(registerPage.isRegistrationSuccess(),
                    "Expected initial registration to succeed before duplicate check");

            new HomePage(getPage()).clickLogout();

            navigateTo("/register");
            RegisterPage duplicateRegisterPage = new RegisterPage(getPage());
            duplicateRegisterPage.selectGender("male");
            duplicateRegisterPage.fillRegistrationForm(
                    "Alex", "QA Tester", existingEmail, "QA Corp", dynamicPassword, dynamicPassword);
            duplicateRegisterPage.clickRegisterButton();

            Assert.assertTrue(duplicateRegisterPage.getValidationSummary().contains("The specified email already exists"),
                    "Expected duplicate email rejection message, got: " + duplicateRegisterPage.getValidationSummary());
        }, () -> DatabaseManager.deleteIsolatedCustomerByEmail(existingEmail));
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-008", requirementId = "REQ-AUTH-004")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify registration fails when password and confirm password do not match")
    public void testRegistrationPasswordMismatch() {
        navigateTo("/register");
        RegisterPage registerPage = new RegisterPage(getPage());

        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 8);
        registerPage.fillRegistrationForm("Alex", "QA Tester", "mismatch_" + uniqueSuffix + "@example.com", "QA Corp",
                "PassA_" + uniqueSuffix, "PassB_" + uniqueSuffix);
        registerPage.clickRegisterButton();

        Assert.assertTrue(registerPage.getConfirmPasswordError().contains("The password and confirmation password do not match."),
                "Expected password mismatch confirmation error");
    }

    @Test(groups = {"ui", "auth", "smoke"})
    @TestCase(value = "TC-AUTH-009", requirementId = "REQ-AUTH-005")
    @Severity(SeverityLevel.BLOCKER)
    @Description("Verify customer login with valid registered credentials")
    public void testCustomerLoginValidCredentials() {
        withCustomer(customer -> {
            HomePage home = new HomePage(getPage());
            home.clickLogout();
            navigateTo("/login");
            new LoginPage(getPage()).login(customer.email(), customer.password());
            Assert.assertTrue(home.isCustomerLoggedIn());
            navigateTo("/customer/info");
            com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(getPage().locator("#Email"))
                    .hasValue(customer.email());
        });
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-010", requirementId = "REQ-AUTH-006")
    @Severity(SeverityLevel.CRITICAL)
    public void testUnregisteredLogin() {
        navigateTo("/login");
        LoginPage form = new LoginPage(getPage());
        form.login(UUID.randomUUID() + "@example.com", "Invalid_" + UUID.randomUUID());
        Assert.assertTrue(form.getErrorMessage().contains("Login was unsuccessful"));
        Assert.assertTrue(new HomePage(getPage()).isLoginLinkVisible());
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-011", requirementId = "REQ-AUTH-006")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify customer login with invalid password displays authentication error")
    public void testCustomerLoginInvalidPassword() {
        String isolatedEmail = DatabaseManager.newCustomerEmail(false);
        String validPassword = "QaAuth@" + UUID.randomUUID().toString().substring(0, 8);
        String invalidPassword = "Invalid_" + UUID.randomUUID().toString().substring(0, 8);

        runWithCleanup("invalid password login " + isolatedEmail, () -> {
            navigateTo("/register");
            RegisterPage registerPage = new RegisterPage(getPage());
            registerPage.selectGender("male");
            registerPage.fillRegistrationForm(
                    "Alex", "QA Tester", isolatedEmail, "QA Corp", validPassword, validPassword);
            registerPage.clickRegisterButton();
            Assert.assertTrue(registerPage.isRegistrationSuccess(),
                    "Expected isolated customer registration to succeed before invalid-password check");

            new HomePage(getPage()).clickLogout();

            navigateTo("/login");
            LoginPage loginPage = new LoginPage(getPage());
            loginPage.login(isolatedEmail, invalidPassword);

            Assert.assertTrue(loginPage.isErrorMessageDisplayed(), "Expected login error message");
            Assert.assertTrue(loginPage.getErrorMessage().contains("Login was unsuccessful"),
                    "Expected error message indicating login failure");
        }, () -> DatabaseManager.deleteIsolatedCustomerByEmail(isolatedEmail));
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-012", requirementId = "REQ-AUTH-006")
    @Severity(SeverityLevel.NORMAL)
    @Description("Verify customer login validation when email field is blank")
    public void testCustomerLoginBlankEmail() {
        navigateTo("/login");
        LoginPage loginPage = new LoginPage(getPage());

        loginPage.login("", "Invalid_" + UUID.randomUUID().toString().substring(0, 8));

        Assert.assertTrue(loginPage.getEmailError().contains("Please enter your email"),
                "Expected please enter your email error");
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-013", requirementId = "REQ-AUTH-007")
    @Severity(SeverityLevel.CRITICAL)
    @Description("Verify customer logout clears session and restores login link in header")
    public void testCustomerLogout() {
        withCustomer(customer -> {
            HomePage home = new HomePage(getPage());
            home.clickLogout();
            Assert.assertTrue(home.isLoginLinkVisible());
            navigateTo("/customer/info");
            com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(getPage())
                    .hasURL(java.util.regex.Pattern.compile(".*/login.*"));
        });
    }

    @Test(groups = {"ui", "auth"})
    @TestCase(value = "TC-AUTH-007", requirementId = "REQ-AUTH-004")
    @Severity(SeverityLevel.NORMAL)
    public void testPasswordBelowMinimum() {
        String email = DatabaseManager.newCustomerEmail(false);
        runWithCleanup("short password", () -> {
            navigateTo("/register");
            RegisterPage form = new RegisterPage(getPage());
            form.fillRegistrationForm("QA", "Tester", email, "QA", "Aa1!a", "Aa1!a");
            form.clickRegisterButton();
            com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat(
                    getPage().locator("#Password-error, .validation-summary-errors").first()).containsText("6");
            Assert.assertFalse(DatabaseManager.customerExists(email));
        }, () -> DatabaseManager.deleteIsolatedCustomerByEmail(email));
    }
}
