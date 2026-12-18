package com.vyaparlux.service;

import com.vyaparlux.dao.CustomerDao;
import com.vyaparlux.model.Customer;
import com.google.gson.JsonObject;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

public final class CustomerService {
    private final CustomerDao dao=new CustomerDao();
    public List<Customer> list(long companyId)throws SQLException{return dao.findActiveByCompany(companyId);}
    public long create(long companyId,JsonObject b)throws SQLException{
        String name=value(b,"name"); if(name.isBlank()||name.length()>160)throw new IllegalArgumentException("Customer name is required (maximum 160 characters).");
        String mobile=value(b,"mobile");if(mobile.length()>20)throw new IllegalArgumentException("Mobile number is too long.");
        String email=value(b,"email");if(!email.isBlank()&&!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))throw new IllegalArgumentException("Enter a valid email address.");
        String code=value(b,"stateCode");if(!code.isBlank()&&!code.matches("[0-9]{2}"))throw new IllegalArgumentException("State code must contain two digits.");
        return dao.insert(new Customer(0,companyId,name,mobile,email,value(b,"address"),value(b,"shippingAddress"),value(b,"gstin"),value(b,"state"),code,BigDecimal.ZERO));
    }
    private String value(JsonObject b,String key){return b.has(key)&&!b.get(key).isJsonNull()?b.get(key).getAsString().trim():"";}
}
