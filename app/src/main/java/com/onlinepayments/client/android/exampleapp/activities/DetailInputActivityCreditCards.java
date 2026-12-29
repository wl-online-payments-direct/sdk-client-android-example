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

import android.os.Bundle;
import android.view.View;
import android.widget.EditText;

import androidx.annotation.NonNull;

import com.onlinepayments.client.android.exampleapp.R;
import com.onlinepayments.client.android.exampleapp.configuration.Constants;
import com.onlinepayments.client.android.exampleapp.dialog.DialogUtil;
import com.onlinepayments.client.android.exampleapp.exception.IinStatusNotKnownException;
import com.onlinepayments.client.android.exampleapp.render.iinlookup.IinLookupTextWatcher;
import com.onlinepayments.client.android.exampleapp.render.persister.IinDetailsPersister;
import com.onlinepayments.client.android.exampleapp.view.detailview.DetailInputViewCreditCard;
import com.onlinepayments.client.android.exampleapp.view.detailview.DetailInputViewCreditCardImpl;
import com.onlinepayments.sdk.client.android.domain.exceptions.SdkException;
import com.onlinepayments.sdk.client.android.domain.iin.IinDetail;
import com.onlinepayments.sdk.client.android.domain.iin.IinDetailsResponse;
import com.onlinepayments.sdk.client.android.domain.paymentProduct.BasicPaymentProduct;
import com.onlinepayments.sdk.client.android.domain.paymentProduct.PaymentProduct;
import com.onlinepayments.sdk.client.android.facade.listeners.IinLookupResponseListener;
import com.onlinepayments.sdk.client.android.facade.listeners.PaymentProductResponseListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Extension to DetailInputActivity that adds extra functionality for credit card payment products
 */
public class DetailInputActivityCreditCards extends DetailInputActivity implements
    View.OnClickListener {

    private DetailInputViewCreditCard fieldView;

    private IinDetailsPersister iinDetailsPersister;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // setContentView will be called by super

        fieldView = new DetailInputViewCreditCardImpl(
            this,
            R.id.detail_input_view_layout_fields_and_buttons
        );

        iinDetailsPersister = new IinDetailsPersister();

        if (savedInstanceState != null) {
            initializeSavedInstanceStateData(savedInstanceState);
        }
    }

    private void initializeSavedInstanceStateData(Bundle savedInstanceState) {
        if (savedInstanceState.getSerializable(Constants.BUNDLE_IINDETAILSPERSISTER) != null) {
            iinDetailsPersister =
                (IinDetailsPersister) savedInstanceState.getSerializable(Constants.BUNDLE_IINDETAILSPERSISTER);
        }
    }

    @Override
    public void onStart() {
        super.onStart();

        boolean hasAccountOnFile = inputDataPersister.getAccountOnFile() != null;

        IinLookupTextWatcher iinLookupTextWatcher = new IinLookupTextWatcher(
            this, sdk, paymentContext, new IinLookupResponseListener() {
            @Override
            public void onSuccess(@NonNull IinDetailsResponse response) {
                handleIinDetailsResponse(response);
            }

            @Override
            public void onFailure(@NonNull SdkException e) {
                handleApiErrorOrException(e);
            }
        }
        );

        fieldView.initializeCreditCardField(
            iinLookupTextWatcher,
            inputDataPersister,
            iinDetailsPersister,
            hasAccountOnFile
        );

        if (inputDataPersister.isPaymentProduct()) {
            fieldView.renderPaymentProductLogoByIdInCreditCardField(inputDataPersister.getPaymentProduct());
        }

        if (iinDetailsPersister.getIinDetailsResponse() != null) {
            getCoBrandProductsAndRenderNotification(iinDetailsPersister.getIinDetailsResponse());
        }
    }

    // This function alters the view so that it matches the IinStatus "UNKNOWN"
    private void handleIinStatusUnknown() {
        fieldView.renderLuhnValidationMessage();
        fieldView.removeDrawableInEditText();
        fieldView.removeCoBrandNotification();
        fieldView.deactivatePayButton();
    }

    // This function alters the view so that it matches the IinStatus "NOT_ENOUGH_DIGITS"
    private void handleIinStatusNotEnoughDigits() {
        fieldView.removeCreditCardValidationMessage();
        fieldView.removeCoBrandNotification();
        if (!inputDataPersister.isPaymentProduct()) {
            fieldView.deactivatePayButton();
        }
    }

    // This function alters the. view so that it matches the IinStatus "EXISTING_BUT_NOT_ALLOWED"
    private void handleIinStatusExistingButNotAllowed() {
        fieldView.renderNotAllowedInContextValidationMessage();
        fieldView.removeDrawableInEditText();
        fieldView.removeCoBrandNotification();
        fieldView.deactivatePayButton();
    }

    // This function alters the view so that it is compliant with the IinStatus "EXISTING_BUT_NOT_ALLOWED"
    private void handleIinStatusSupported(IinDetailsResponse response) {
        fieldView.removeCreditCardValidationMessage();
        fieldView.activatePayButton();

        // Find whether the brand, chosen by the user on the payment product selection screen, is in the IinResponse
        // and whether the chosen product can be paid with in the current paymentContext
        List<IinDetail> coBrands = response.getCoBrands();
        if (coBrands != null) {
            for (IinDetail coBrand : coBrands) {
                if (Boolean.TRUE.equals(coBrand.isAllowedInContext()) && Objects.equals(
                    String.valueOf(
                        inputDataPersister.getPaymentProduct().getId()),
                    coBrand.getPaymentProductId()
                )) {

                    // Show the corresponding logo for the Payment Product
                    fieldView.renderPaymentProductLogoByIdInCreditCardField(inputDataPersister.getPaymentProduct());

                    // Show the user that he can possibly switch to another brand with the same card number
                    getCoBrandProductsAndRenderNotification(response);
                    return;
                }
            }
        }

        // We now know that the user entered a completely different payment product, retrieve this
        // product and then re-render the view from the getPaymentProduct callback
        retrieveNewPaymentProduct(response.getPaymentProductId());
    }

    private void getCoBrandProductsAndRenderNotification(IinDetailsResponse response) {

        // If the currently known iinDetailsResponse within this activity is not null, check whether
        // co-brand notifications need to be shown.
        if (response != null) {

            // Retrieve the co-brands from the iinDetailsResponse
            final List<IinDetail> coBrands = response.getCoBrands();

            // Remove all co-brands that cannot be payed with
            if (coBrands != null && !coBrands.isEmpty()) {

                // Create a list to store all allowed paymentProducts
                final List<BasicPaymentProduct> paymentProductsAllowedInContext =
                    new ArrayList<>(4);

                // Count only the allowed co-brands, as only those are retrieved below
                int allowedCoBrandCount = 0;
                for (IinDetail iinDetail : coBrands) {
                    if (Boolean.TRUE.equals(iinDetail.isAllowedInContext())) {
                        allowedCoBrandCount++;
                    }
                }

                final AtomicInteger count = new AtomicInteger(allowedCoBrandCount);
                // Add the allowed paymentProducts to the list
                for (IinDetail iinDetail : coBrands) {
                    if (Boolean.TRUE.equals(iinDetail.isAllowedInContext())) {

                        // Load the paymentProducts that are allowed in context, so they can be rendered in the possible coBrand list
                        assert iinDetail.getPaymentProductId() != null;
                        sdk.getPaymentProduct(
                            Integer.parseInt(iinDetail.getPaymentProductId()),
                            paymentContext,
                            new PaymentProductResponseListener() {
                                @Override
                                public void onSuccess(@NonNull PaymentProduct paymentProduct) {
                                    paymentProductsAllowedInContext.add(paymentProduct);
                                    if (count.decrementAndGet() < 1) {
                                        // All of the payment products have been retrieved
                                        fieldView.renderCoBrandNotification(
                                            paymentProductsAllowedInContext,
                                            DetailInputActivityCreditCards.this
                                        );
                                    }
                                }

                                @Override
                                public void onFailure(@NonNull SdkException e) {
                                    handleApiErrorOrException(e);
                                }
                            }
                        );
                    }
                }
            }
        }
    }

    /**
     * This method is invoked when the user selects a different payment product from the CoBrand
     * notification view.
     */
    @Override
    public void onClick(View view) {

        // Retrieve the PaymentProduct from the view
        PaymentProduct paymentProduct = (PaymentProduct) view.getTag();

        // Update the logo in the edit text
        fieldView.renderPaymentProductLogoByIdInCreditCardField(paymentProduct);

        // Update the request to use the new paymentProduct
        inputDataPersister.setPaymentProduct(paymentProduct);

        retrieveNewPaymentProduct(String.valueOf(paymentProduct.getId()));
    }

    private void retrieveNewPaymentProduct(String paymentProductId) {
        sdk.getPaymentProduct(
            Integer.parseInt(paymentProductId),
            paymentContext,
            new PaymentProductResponseListener() {
                @Override
                public void onSuccess(@NonNull PaymentProduct paymentProduct) {
                    inputDataPersister.setPaymentProduct(paymentProduct);
                    View v = fieldView.getViewWithFocus();
                    if (v instanceof EditText) {
                        inputDataPersister.setFocusFieldId((String) v.getTag());
                        inputDataPersister.setCursorPosition(((EditText) v).getSelectionStart());
                    }

                    fieldView.removeAllFieldViews();
                    rendered = false;

                    // Call renderDynamicContent and onStart to re-render all views
                    renderDynamicContent();
                    onStart();
                }

                @Override
                public void onFailure(@NonNull SdkException e) {
                    handleApiErrorOrException(e);
                }
            }
        );
    }

    private void showIncorrectPaymentProductError() {
        fieldView.renderLuhnValidationMessage();
        fieldView.removeCoBrandNotification();
        fieldView.deactivatePayButton();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);

        outState.putSerializable(Constants.BUNDLE_IINDETAILSPERSISTER, iinDetailsPersister);
    }

    private void handleIinDetailsResponse(IinDetailsResponse response) {
        iinDetailsPersister.setIinDetailsResponse(response);

        // If account on file is not null, check the entered payment product id with the aof product id
        if (inputDataPersister.getAccountOnFile() != null) {
            String accountOnFileProductId =
                String.valueOf(inputDataPersister.getAccountOnFile().getPaymentProductId());
            String iinDetailsResponseProductId = response.getPaymentProductId();

            // If entered card number product id does not equal aof product id, show an error message
            if (!Objects.equals(iinDetailsResponseProductId, accountOnFileProductId)) {
                // show error message
                this.showIncorrectPaymentProductError();
                return;
            }
        }

        switch (Objects.requireNonNull(response.getStatus())) {
            case UNKNOWN:
                handleIinStatusUnknown();
                break;
            case NOT_ENOUGH_DIGITS:
                handleIinStatusNotEnoughDigits();
                break;
            case EXISTING_BUT_NOT_ALLOWED:
                handleIinStatusExistingButNotAllowed();
                break;
            case SUPPORTED:
                handleIinStatusSupported(response);
                break;
            default:
                throw new IinStatusNotKnownException("This IinStatus is not known");
        }
    }

    private void handleApiErrorOrException(SdkException e) {
        DialogUtil.showAlertDialog(
            DetailInputActivityCreditCards.this,
            R.string.errors_title,
            R.string.errors_technicalProblem,
            R.string.app_errors_general_button,
            e.getMessage(),
            null
        );
    }
}
