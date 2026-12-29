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

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.CheckBox;
import android.widget.EditText;

import androidx.annotation.NonNull;

import com.onlinepayments.client.android.exampleapp.R;
import com.onlinepayments.client.android.exampleapp.configuration.Constants;
import com.onlinepayments.client.android.exampleapp.dialog.DialogUtil;
import com.onlinepayments.client.android.exampleapp.model.ShoppingCart;
import com.onlinepayments.client.android.exampleapp.render.persister.InputDataPersister;
import com.onlinepayments.client.android.exampleapp.render.persister.InputValidationPersister;
import com.onlinepayments.client.android.exampleapp.util.SdkManager;
import com.onlinepayments.client.android.exampleapp.view.detailview.DetailInputViewImpl;
import com.onlinepayments.sdk.client.android.domain.PaymentContextWithAmount;
import com.onlinepayments.sdk.client.android.domain.accountOnFile.AccountOnFile;
import com.onlinepayments.sdk.client.android.domain.exceptions.SdkException;
import com.onlinepayments.sdk.client.android.domain.paymentProduct.PaymentProduct;
import com.onlinepayments.sdk.client.android.domain.paymentRequest.EncryptedRequest;
import com.onlinepayments.sdk.client.android.domain.validation.ValidationErrorMessage;
import com.onlinepayments.sdk.client.android.facade.OnlinePaymentsSdk;
import com.onlinepayments.sdk.client.android.facade.listeners.PaymentRequestPreparedListener;

import java.util.List;

/**
 * DetailInputActivity in which users will be asked for their payment details.
 */
public class DetailInputActivity extends ShoppingCartActivity {

    protected DetailInputViewImpl fieldView;

    protected OnlinePaymentsSdk sdk;

    // The PaymentProduct and possibly Account On File for which the input details are requested in this Activity
    protected PaymentProduct paymentProduct;
    protected AccountOnFile accountOnFile;

    protected InputDataPersister inputDataPersister;
    protected PaymentContextWithAmount paymentContext;
    protected ShoppingCart shoppingCart;

    protected InputValidationPersister inputValidationPersister;

    // Boolean that will determine whether the view has already been rendered, or needs to be rendered again
    protected boolean rendered;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_render_payment_input);

        // Set 'rendered' to false, as we know that nothing is rendered since onCreate has been called
        rendered = false;

        fieldView = new DetailInputViewImpl(this, R.id.detail_input_view_layout_fields_and_buttons);

        // The sdk is lost when Android stops the app in the background. Go back to the payment product
        // selection, which initializes it again.
        if (!SdkManager.isInitialized()) {
            finish();
            return;
        }

        loadIntentData();

        inputDataPersister = new InputDataPersister(paymentProduct);
        if (accountOnFile != null) {
            inputDataPersister.setAccountOnFile(accountOnFile);
        }

        inputValidationPersister = new InputValidationPersister(paymentProduct, accountOnFile);

        if (savedInstanceState != null) {
            initializeSavedInstanceStateData(savedInstanceState);
        }

        renderDynamicContent();
    }

    private void loadIntentData() {
        Intent intent = getIntent();
        sdk = SdkManager.getSdk();

        paymentProduct =
            (PaymentProduct) intent.getSerializableExtra(Constants.INTENT_SELECTED_ITEM);
        accountOnFile =
            (AccountOnFile) intent.getSerializableExtra(Constants.INTENT_SELECTED_ACCOUNT_ON_FILE);
        paymentContext =
            (PaymentContextWithAmount) intent.getSerializableExtra(Constants.INTENT_PAYMENT_CONTEXT);
        shoppingCart = (ShoppingCart) intent.getSerializableExtra(Constants.INTENT_SHOPPINGCART);

        if (sdk == null || paymentProduct == null || paymentContext == null || shoppingCart == null) {
            throw new IllegalStateException(
                "sdk, paymentProduct, paymentContext and shoppingCart may not be null");
        }
    }

    private void initializeSavedInstanceStateData(@NonNull Bundle savedInstanceState) {
        if (savedInstanceState.getSerializable(Constants.BUNDLE_INPUTDATAPERSISTER) != null) {
            inputDataPersister =
                (InputDataPersister) savedInstanceState.getSerializable(Constants.BUNDLE_INPUTDATAPERSISTER);
        }
        if (savedInstanceState.getSerializable(Constants.BUNDLE_INPUTVALIDATIONPERSISTER) != null) {
            inputValidationPersister =
                (InputValidationPersister) savedInstanceState.getSerializable(Constants.BUNDLE_INPUTVALIDATIONPERSISTER);
        }
    }

    @Override
    public void onStart() {
        super.onStart();
    }

    protected void renderDynamicContent() {
        if (!rendered) {
            fieldView.renderDynamicContent(
                inputDataPersister,
                paymentContext,
                inputValidationPersister
            );
            initializeRememberMeCheckBox();
            if (inputDataPersister.isPaymentProduct()) {
                fieldView.activatePayButton();
            } else {
                fieldView.deactivatePayButton();
            }
            fieldView.setFocusAndCursorPosition(
                inputDataPersister.getFocusFieldId(),
                inputDataPersister.getCursorPosition()
            );
            rendered = true;
        }
    }

    private void initializeRememberMeCheckBox() {
        // Show remember me checkbox when storing as account on file is allowed
        if (inputDataPersister.isPaymentProduct()) {
            PaymentProduct paymentProduct = inputDataPersister.getPaymentProduct();
            if (Boolean.TRUE.equals(paymentProduct.getAllowsTokenization()) && // Tokenization allowed?
                inputDataPersister.getAccountOnFile() == null) {            // AccountOnFile not already set?

                fieldView.renderRememberMeCheckBox(inputDataPersister.isRememberMe());
            }
        }
    }

    // The callback method for when the user presses "pay"
    public void submitInputFields(View v) {
        // Remove all validation error messages and tooltip texts, maybe re-render them when we know
        // that the input is still not correct
        hideTooltipAndErrorViews();

        // Validate the input
        List<ValidationErrorMessage> errorMessages =
            inputValidationPersister.storeAndValidateInput(inputDataPersister);

        // If there is invalid input, render error messages
        if (errorMessages.isEmpty()) {

            fieldView.showLoadDialog();

            sdk.encryptPaymentRequest(
                inputValidationPersister.getPaymentRequest(), new PaymentRequestPreparedListener() {
                    @Override
                    public void onSuccess(EncryptedRequest encryptedRequest) {
                        handlePreparedPaymentRequest(encryptedRequest);
                    }

                    @Override
                    public void onFailure(@NonNull SdkException e) {
                        handlePaymentRequestPreparationFailed();
                    }
                }
            );
        } else {
            // Render validation messages for the invalid fields
            renderValidationMessages();
        }
    }

    protected void hideTooltipAndErrorViews() {
        fieldView.hideTooltipAndErrorViews(inputValidationPersister);
    }

    protected void renderValidationMessages() {
        fieldView.renderValidationMessages(
            inputValidationPersister,
            inputDataPersister.getPaymentProduct()
        );
    }

    // The callback method for when the user alters the rememberMe checkbox
    public void rememberMeClicked(View v) {
        CheckBox checkBox = (CheckBox) v;
        inputDataPersister.setRememberMe(checkBox.isChecked());
    }

    // The callback method for when the user presses "cancel"
    public void backToPaymentProductScreen(View v) {
        this.finish();
    }

    @SuppressWarnings("unused")
    public void handlePreparedPaymentRequest(EncryptedRequest encryptedPaymentRequest) {

        // Hide progressDialog
        fieldView.hideLoadDialog();

        // Send the PreparedPaymentRequest to the merchant server, this contains a blob of encrypted values + base64encoded metadata
        //
        // Depending on the response from the merchant server, redirect to one of the following pages:
        //
        // - Successful page if the payment is done
        // - Unsuccessful page when the payment result is unsuccessful, you must supply a paymentProductId and an errorCode which will be translated
        // - Web view page to show an instructions page, or to go to a third party payment page
        //
        // Successful and Unsuccessful results have to be redirected to PaymentResultActivity

        // When the the payment result has come back, go to the successful/unsuccessful page:
        Intent paymentResultIntent = new Intent(this, PaymentResultActivity.class);

        // put shopping cart and payment request inside the intent
        paymentResultIntent.putExtra(Constants.INTENT_SHOPPINGCART, shoppingCart);
        paymentResultIntent.putExtra(Constants.INTENT_PAYMENT_CONTEXT, paymentContext);
        paymentResultIntent.putExtra(Constants.INTENT_ENCRYPTED_FIELDS_DATA, encryptedPaymentRequest.getEncryptedCustomerInput());

        startActivity(paymentResultIntent);
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        // Save the current active field and cursor position
        View v = fieldView.getViewWithFocus();
        if (v instanceof EditText) {
            inputDataPersister.setFocusFieldId((String) v.getTag());
            inputDataPersister.setCursorPosition(((EditText) v).getSelectionStart());
        }

        outState.putSerializable(Constants.BUNDLE_INPUTDATAPERSISTER, inputDataPersister);
        outState.putSerializable(
            Constants.BUNDLE_INPUTVALIDATIONPERSISTER,
            inputValidationPersister
        );
        outState.putBoolean(Constants.BUNDLE_RENDERED, rendered);

        super.onSaveInstanceState(outState);
    }

    private void handlePaymentRequestPreparationFailed() {
        fieldView.hideLoadDialog();
        showTechnicalErrorDialog();
    }

    private void showTechnicalErrorDialog() {
        DialogUtil.showAlertDialog(
            DetailInputActivity.this,
            R.string.errors_title,
            R.string.errors_technicalProblem,
            R.string.app_errors_general_button,
            null,
            null
        );
    }
}
