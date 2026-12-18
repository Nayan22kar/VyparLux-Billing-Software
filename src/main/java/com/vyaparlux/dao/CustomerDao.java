package com.vyaparlux.dao;

import com.vyaparlux.model.Customer;
import com.vyaparlux.util.DBConnection;
import java.sql.*;
import java.util.*;

public final class CustomerDao {
    public List<Customer> findActiveByCompany(long companyId) throws SQLException {
        String sql = "SELECT id,company_id,name,mobile,email,address,shipping_address,gstin,state,state_code,opening_balance FROM customers WHERE company_id=? AND active=1 ORDER BY name";
        try (Connection c=DBConnection.getConnection(); PreparedStatement s=c.prepareStatement(sql)) {
            s.setLong(1,companyId);
            try (ResultSet r=s.executeQuery()) {
                List<Customer> result=new ArrayList<>();
                while(r.next()) result.add(new Customer(r.getLong("id"),r.getLong("company_id"),r.getString("name"),r.getString("mobile"),r.getString("email"),r.getString("address"),r.getString("shipping_address"),r.getString("gstin"),r.getString("state"),r.getString("state_code"),r.getBigDecimal("opening_balance")));
                return result;
            }
        }
    }
    public long insert(Customer x) throws SQLException {
        String sql="INSERT INTO customers(company_id,name,mobile,email,address,shipping_address,gstin,state,state_code,opening_balance) VALUES(?,?,?,?,?,?,?,?,?,?)";
        try(Connection c=DBConnection.getConnection();PreparedStatement s=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS)){
            s.setLong(1,x.companyId());s.setString(2,x.name());s.setString(3,x.mobile());s.setString(4,x.email());s.setString(5,x.address());s.setString(6,x.shippingAddress());s.setString(7,x.gstin());s.setString(8,x.state());s.setString(9,x.stateCode());s.setBigDecimal(10,x.openingBalance());s.executeUpdate();
            try(ResultSet keys=s.getGeneratedKeys()){if(!keys.next())throw new SQLException("Customer insert did not return an identifier");return keys.getLong(1);}
        }
    }
}
