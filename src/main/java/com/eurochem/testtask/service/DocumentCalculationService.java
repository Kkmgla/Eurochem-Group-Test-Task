package com.eurochem.testtask.service;

import org.springframework.lang.Nullable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class DocumentCalculationService {

    public BigDecimal calculateTotalAmount(BigDecimal amount, BigDecimal vatPercent) {
        BigDecimal vat = amount.multiply(vatPercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return amount.add(vat).setScale(2, RoundingMode.HALF_UP);
    }

    public String invoiceDescription(String stageName) {
        return "Счет на оказание услуги " + stageName + ". По частичной или полной оплате.";
    }

    public String certificateDescription(String stageName) {
        return "Акт об оказанных услугах " + stageName + ". Данный документ подтверждает, что описанные услуги были "
                + "оказаны заказчику исполнителем в полном объеме и надлежащем качестве, а также факт полной оплаты "
                + "оказанных услуг заказчиком.";
    }

    public boolean canCalculate(@Nullable BigDecimal amount, @Nullable BigDecimal vatPercent) {
        return amount != null && vatPercent != null;
    }
}

