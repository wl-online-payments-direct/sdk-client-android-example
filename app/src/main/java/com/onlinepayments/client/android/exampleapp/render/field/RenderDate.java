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

package com.onlinepayments.client.android.exampleapp.render.field;

import android.view.View;
import android.view.ViewGroup;
import android.widget.DatePicker;
import android.widget.DatePicker.OnDateChangedListener;

import com.onlinepayments.client.android.exampleapp.render.persister.InputDataPersister;
import com.onlinepayments.client.android.exampleapp.util.AttributeUtil;
import com.onlinepayments.sdk.client.android.domain.PaymentContextWithAmount;
import com.onlinepayments.sdk.client.android.domain.accountOnFile.AccountOnFile;
import com.onlinepayments.sdk.client.android.domain.accountOnFile.AccountOnFileAttribute;
import com.onlinepayments.sdk.client.android.domain.paymentProduct.productField.PaymentProductField;

import java.security.InvalidParameterException;
import java.util.Calendar;

/**
 * This class handles all rendering of Date fields
 */
public class RenderDate implements RenderInputFieldInterface {

    @Override
    public View renderField(
        PaymentProductField field,
        InputDataPersister inputDataPersister,
        ViewGroup rowView,
        PaymentContextWithAmount paymentContext
    ) {
        if (field == null) {
            throw new InvalidParameterException("Error rendering dateField, field may not be null");
        }

        if (rowView == null) {
            throw new InvalidParameterException("Error rendering dateField, rowView may not be null");
        }

        if (inputDataPersister == null) {
            throw new InvalidParameterException(
                "Error rendering dateField, inputDataPersister may not be null");
        }

        AccountOnFile accountOnFile = inputDataPersister.getAccountOnFile();

        DatePicker datePicker = new DatePicker(rowView.getContext());

        datePicker.setCalendarViewShown(false);
        datePicker.setSpinnersShown(true);

        // Create a listener here, which we can use to provide to all init calls
        OnDateChangedListener listener =
            createOnDateChangedListener(inputDataPersister, field.getId());

        final Calendar c = Calendar.getInstance();
        int year = c.get(Calendar.YEAR);
        int month = c.get(Calendar.MONTH);
        int day = c.get(Calendar.DAY_OF_MONTH);

        datePicker.init(year, month, day, listener);

        // Set values from account on file
        if (accountOnFile != null) {
            for (AccountOnFileAttribute attribute : AttributeUtil.getAttributes(inputDataPersister.getAccountOnFile())) {
                if (attribute.getKey().equals(field.getId())) {
                    String date = attribute.getValue();
                    if (!date.isEmpty()) {
                        setDateFromString(datePicker, date, listener);
                    }

                    if (!accountOnFile.isWritable(attribute.getKey())) {
                        datePicker.setEnabled(false);
                    }
                }
            }
        }

        // get input information from inputDataPersister
        String setDate = inputDataPersister.getValue(field.getId());
        if (setDate != null) {
            setDateFromString(datePicker, setDate, listener);
        }

        rowView.addView(datePicker);

        return datePicker;
    }

    private void setDateFromString(
        DatePicker datePicker,
        String dateString,
        OnDateChangedListener listener
    ) {
        // The date is in YYYYMMDD format, so it can be decomposed like so
        int year = Integer.parseInt(dateString.substring(0, 4));
        int month = Integer.parseInt(dateString.substring(4, 6));
        int day = Integer.parseInt(dateString.substring(6, 8));

        month--; // Months are 0-based in Android
        datePicker.init(year, month, day, listener);
    }

    private OnDateChangedListener createOnDateChangedListener(
        final InputDataPersister inputDataPersister,
        final String fieldId
    ) {
        return (datePicker, year, month, day) -> {
            month++; // Months are 0 based in Android
            String monthString = Integer.toString(month);
            if (monthString.length() == 1) {
                monthString = "0" + month;
            }

            String dayString = Integer.toString(day);
            if (dayString.length() == 1) {
                dayString = "0" + dayString;
            }
            String newDate = year + monthString + dayString;
            inputDataPersister.setValue(fieldId, newDate);
            inputDataPersister.setFocusFieldId(fieldId);
        };
    }
}
