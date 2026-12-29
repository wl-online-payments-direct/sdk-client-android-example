/*
 * Do not remove or alter the notices in this preamble.
 *
 * This software is owned by Worldline and may not be be altered, copied, reproduced, republished, uploaded, posted, transmitted or distributed in any way, without the prior written consent of Worldline.
 *
 * Copyright © 2026 Worldline and/or its affiliates.
 *
 * All rights reserved. License grant and user rights and obligations according to the applicable license agreement.
 *
 * Please contact Worldline for questions regarding license and user rights.
 */

package com.onlinepayments.client.android.exampleapp.activities;

import static com.onlinepayments.client.android.exampleapp.configuration.Constants.GOOGLE_PAY_TOKEN_FIELD_ID;
import static com.onlinepayments.client.android.exampleapp.configuration.Constants.PAYMENTPRODUCTID_GOOGLEPAY;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.fragment.app.FragmentActivity;
import androidx.lifecycle.ViewModel;
import androidx.lifecycle.ViewModelProvider;

import com.onlinepayments.client.android.exampleapp.R;
import com.onlinepayments.client.android.exampleapp.configuration.Constants;
import com.onlinepayments.client.android.exampleapp.model.ShoppingCart;
import com.onlinepayments.client.android.exampleapp.util.SdkManager;
import com.onlinepayments.sdk.client.android.domain.PaymentContextWithAmount;
import com.onlinepayments.sdk.client.android.domain.exceptions.GooglePayException;
import com.onlinepayments.sdk.client.android.domain.exceptions.SdkException;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayAddressFormat;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayAuthorizationResult;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayBillingAddressConfig;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayButtonOptions;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayButtonSize;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayButtonTheme;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayButtonType;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayConfig;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayDisplayItem;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayDisplayItemType;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayPaymentDataUpdate;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayPaymentResult;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayShippingConfig;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayShippingOption;
import com.onlinepayments.sdk.client.android.domain.googlePay.GooglePayTotalStatus;
import com.onlinepayments.sdk.client.android.domain.paymentProduct.PaymentProduct;
import com.onlinepayments.sdk.client.android.domain.paymentRequest.EncryptedRequest;
import com.onlinepayments.sdk.client.android.domain.paymentRequest.PaymentRequest;
import com.onlinepayments.sdk.client.android.facade.OnlinePaymentsSdk;
import com.onlinepayments.sdk.client.android.facade.googlePay.GooglePayComponent;
import com.onlinepayments.sdk.client.android.facade.listeners.GooglePayEventListener;
import com.onlinepayments.sdk.client.android.facade.listeners.GooglePayPaymentSheetCallbacks;
import com.onlinepayments.sdk.client.android.facade.listeners.PaymentProductResponseListener;
import com.onlinepayments.sdk.client.android.facade.listeners.PaymentRequestPreparedListener;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Collections;
import java.util.Currency;
import java.util.List;

/**
 * Google Pay screen: shows the Google Pay button and encrypts the Google Pay token in the payment request.
 */
public class GooglePayActivity extends FragmentActivity {

    private static final String STANDARD_SHIPPING_ID = "standard";
    private static final String EXPRESS_SHIPPING_ID = "express";

    private OnlinePaymentsSdk sdk;
    private GooglePayComponent googlePay;
    private PaymentContextWithAmount paymentContext;
    private ShoppingCart shoppingCart;
    private ProgressBar loadingIndicator;
    private TokenViewModel tokenViewModel;

    /**
     * With onPaymentAuthorized the token arrives there, not in onPaymentSuccess. Kept here to survive a rotation.
     */
    public static class TokenViewModel extends ViewModel {
        private String authorizedToken;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_google_pay);

        // The sdk is lost when Android stops the app in the background. Go back to the payment product
        // selection, which initializes it again.
        if (!SdkManager.isInitialized()) {
            finish();
            return;
        }

        Intent intent = getIntent();
        paymentContext =
            (PaymentContextWithAmount) intent.getSerializableExtra(Constants.INTENT_PAYMENT_CONTEXT);
        shoppingCart = (ShoppingCart) intent.getSerializableExtra(Constants.INTENT_SHOPPINGCART);
        String merchantId = intent.getStringExtra(Constants.MERCHANT_MERCHANT_IDENTIFIER);
        String merchantName = intent.getStringExtra(Constants.MERCHANT_NAME);

        sdk = SdkManager.getSdk();
        tokenViewModel = new ViewModelProvider(this).get(TokenViewModel.class);
        loadingIndicator = findViewById(R.id.google_pay_loading_indicator);

        TextView amountText = findViewById(R.id.google_pay_amount);
        amountText.setText(getString(R.string.google_pay_amount_to_pay, formatAmount()));

        googlePay = sdk.googlePay(
            this,
            createGooglePayConfig(merchantId, merchantName),
            createGooglePayEventListener(),
            createPaymentSheetCallbacks()
        );

        FrameLayout container = findViewById(R.id.google_pay_button_container);
        googlePay.mount(container, paymentContext);
    }

    private GooglePayConfig createGooglePayConfig(String merchantId, String merchantName) {
        GooglePayConfig config = new GooglePayConfig(merchantId, merchantName);

        GooglePayButtonOptions buttonOptions = new GooglePayButtonOptions();
        buttonOptions.setType(GooglePayButtonType.BUY);
        buttonOptions.setTheme(GooglePayButtonTheme.DARK);
        buttonOptions.setCornerRadius(24);
        buttonOptions.setSize(GooglePayButtonSize.MATCH_PARENT);
        config.setButton(buttonOptions);

        config.setEmailRequired(true);
        config.setBillingAddress(new GooglePayBillingAddressConfig(GooglePayAddressFormat.FULL, true));

        GooglePayShippingConfig shipping = new GooglePayShippingConfig();
        shipping.setPhoneNumberRequired(true);
        shipping.setOptions(createShippingOptions());
        shipping.setDefaultSelectedOptionId(STANDARD_SHIPPING_ID);
        config.setShipping(shipping);

        config.setDisplayItems(Collections.singletonList(
            new GooglePayDisplayItem("Subtotal", GooglePayDisplayItemType.SUBTOTAL, getAmount())
        ));
        config.setTotalLabel("Total");
        config.setTotalStatus(GooglePayTotalStatus.ESTIMATED);

        return config;
    }

    private GooglePayEventListener createGooglePayEventListener() {
        return new GooglePayEventListener() {
            @Override
            public void onPaymentSuccess(@NonNull GooglePayPaymentResult result) {
                // With onPaymentAuthorized the token arrives there, not in onPaymentSuccess.
                String token = result.getEncryptedPaymentData() != null
                    ? result.getEncryptedPaymentData()
                    : tokenViewModel.authorizedToken;

                if (token == null) {
                    showError("Google Pay error: no payment token");
                    return;
                }

                encryptToken(token);
            }

            @Override
            public void onPaymentCancel() {
                // The customer closed the payment sheet; the Google Pay button stays available.
            }

            @Override
            public void onPaymentError(@NonNull SdkException exception) {
                // Google Pay is not available for this customer on this device, or not set up for the merchant.
                boolean isNotAvailable = exception instanceof GooglePayException
                    && GooglePayException.REASON_NOT_AVAILABLE.equals(((GooglePayException) exception).getReason());
                String message = isNotAvailable
                    ? getString(R.string.google_pay_not_available)
                    : "Google Pay error: " + exception.getMessage();

                Toast.makeText(GooglePayActivity.this, message, Toast.LENGTH_LONG).show();
            }
        };
    }

    private GooglePayPaymentSheetCallbacks createPaymentSheetCallbacks() {
        long amount = getAmount();

        return new GooglePayPaymentSheetCallbacks(
            (payment, completion) -> {
                // Keep the token for onPaymentSuccess; a real shop would authorize the payment here.
                tokenViewModel.authorizedToken = payment.getEncryptedPaymentData();
                completion.complete(GooglePayAuthorizationResult.success());
            },
            (change, completion) -> {
                long shippingCost = EXPRESS_SHIPPING_ID.equals(change.getShippingOptionId()) ? 800L : 300L;
                GooglePayPaymentDataUpdate update = new GooglePayPaymentDataUpdate();
                update.setTotal(amount + shippingCost);
                update.setTotalStatus(GooglePayTotalStatus.FINAL);
                update.setDisplayItems(Arrays.asList(
                    new GooglePayDisplayItem("Subtotal", GooglePayDisplayItemType.SUBTOTAL, amount),
                    new GooglePayDisplayItem("Shipping", GooglePayDisplayItemType.SHIPPING_OPTION, shippingCost)
                ));
                update.setShippingOptions(createShippingOptions());
                completion.complete(update);
            }
        );
    }

    /**
     * Puts the Google Pay token in the payment request of product 320 and encrypts it (Create Payment option 2).
     */
    private void encryptToken(String token) {
        loadingIndicator.setVisibility(View.VISIBLE);

        sdk.getPaymentProduct(PAYMENTPRODUCTID_GOOGLEPAY, paymentContext, new PaymentProductResponseListener() {
            @Override
            public void onSuccess(@NonNull PaymentProduct paymentProduct) {
                PaymentRequest paymentRequest = new PaymentRequest(paymentProduct, null, false);
                paymentRequest.setValue(GOOGLE_PAY_TOKEN_FIELD_ID, token);

                sdk.encryptPaymentRequest(paymentRequest, new PaymentRequestPreparedListener() {
                    @Override
                    public void onSuccess(@NonNull EncryptedRequest encryptedRequest) {
                        showPaymentResult(encryptedRequest.getEncryptedCustomerInput());
                    }

                    @Override
                    public void onFailure(@NonNull SdkException exception) {
                        showError("Encryption failed: " + exception.getMessage());
                    }
                });
            }

            @Override
            public void onFailure(@NonNull SdkException exception) {
                showError("Payment product 320 failed: " + exception.getMessage());
            }
        });
    }

    private void showPaymentResult(String encryptedCustomerInput) {
        loadingIndicator.setVisibility(View.GONE);

        Intent paymentResultIntent = new Intent(this, PaymentResultActivity.class);
        paymentResultIntent.putExtra(Constants.INTENT_SHOPPINGCART, shoppingCart);
        paymentResultIntent.putExtra(Constants.INTENT_PAYMENT_CONTEXT, paymentContext);
        paymentResultIntent.putExtra(Constants.INTENT_ENCRYPTED_FIELDS_DATA, encryptedCustomerInput);
        startActivity(paymentResultIntent);
    }

    private void showError(String message) {
        loadingIndicator.setVisibility(View.GONE);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private List<GooglePayShippingOption> createShippingOptions() {
        return Arrays.asList(
            new GooglePayShippingOption(STANDARD_SHIPPING_ID, "Standard", "3-5 days"),
            new GooglePayShippingOption(EXPRESS_SHIPPING_ID, "Express", "Tomorrow")
        );
    }

    private long getAmount() {
        Long amount = paymentContext.getAmountOfMoney().getAmount();

        return amount != null ? amount : 0L;
    }

    private String formatAmount() {
        String currencyCode = paymentContext.getAmountOfMoney().getCurrencyCode();
        int fractionDigits;

        try {
            fractionDigits = Math.max(Currency.getInstance(currencyCode).getDefaultFractionDigits(), 0);
        } catch (IllegalArgumentException exception) {
            fractionDigits = 2;
        }

        return BigDecimal.valueOf(getAmount(), fractionDigits).toPlainString() + " " + currencyCode;
    }
}
