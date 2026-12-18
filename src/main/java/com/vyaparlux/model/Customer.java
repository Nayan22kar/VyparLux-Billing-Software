package com.vyaparlux.model;

import java.math.BigDecimal;

public record Customer(long id, long companyId, String name, String mobile, String email,
                       String address, String shippingAddress, String gstin,
                       String state, String stateCode, BigDecimal openingBalance) { }
