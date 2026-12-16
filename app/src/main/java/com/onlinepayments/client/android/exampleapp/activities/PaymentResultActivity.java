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

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.onlinepayments.client.android.exampleapp.R;
import com.onlinepayments.client.android.exampleapp.configuration.Constants;

public class PaymentResultActivity extends ShoppingCartActivity {

    private static final String CLIPBOARD_ENCRYPTED_FIELDS_DATA_LABEL = "Encrypted fields data";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment_result);

        // Get the views for displaying the result
        TextView paymentResultTitle = findViewById(R.id.payment_result_title);
        TextView paymentResultDescription = findViewById(R.id.payment_result_description);

        // Retrieve error message from paymentInputIntent
        Intent paymentInputIntent = getIntent();
        String errorMessage = paymentInputIntent.getStringExtra(Constants.INTENT_ERRORMESSAGE);

        String title = errorMessage == null
            ? getString(R.string.app_result_success_title)
            : getString(R.string.app_result_failed_title);

        String description = errorMessage == null
            ? getString(R.string.app_result_success_bodyText)
            : getString(R.string.app_result_failed_bodyText);

        paymentResultTitle.setText(title);
        paymentResultDescription.setText(description);

        // Show the encrypted fields data that must be used in the Create Payment request
        String encryptedFieldsData = paymentInputIntent.getStringExtra(Constants.INTENT_ENCRYPTED_FIELDS_DATA);
        if (encryptedFieldsData != null) {
            initEncryptedFieldsDataSection(encryptedFieldsData);
        }

        findViewById(R.id.payment_result_return_to_start).setOnClickListener(view -> returnToStart());
    }

    private void initEncryptedFieldsDataSection(String encryptedFieldsData) {
        View encryptedFieldsDataContainer = findViewById(R.id.payment_result_encrypted_fields_data_container);
        TextView encryptedFieldsDataText = findViewById(R.id.payment_result_encrypted_fields_data);
        encryptedFieldsDataText.setText(encryptedFieldsData);

        findViewById(R.id.payment_result_encrypted_fields_data_section).setVisibility(View.VISIBLE);
        findViewById(R.id.payment_result_show_encrypted_fields_data).setOnClickListener(
            view -> encryptedFieldsDataContainer.setVisibility(View.VISIBLE)
        );
        findViewById(R.id.payment_result_copy_encrypted_fields_data).setOnClickListener(view -> {
            ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText(CLIPBOARD_ENCRYPTED_FIELDS_DATA_LABEL, encryptedFieldsData));
        });
    }

    private void returnToStart() {
        Intent startPageIntent = new Intent(this, StartPageActivity.class);
        startPageIntent.setFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(startPageIntent);
        finish();
    }
}
