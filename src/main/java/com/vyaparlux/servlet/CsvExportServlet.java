package com.vyaparlux.servlet;

import com.vyaparlux.util.DBConnection;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.io.*;
import java.sql.*;

@WebServlet("/csv/*")
public class CsvExportServlet extends HttpServlet {
    protected void doGet(HttpServletRequest req,HttpServletResponse resp)throws IOException{
        HttpSession session=req.getSession(false);long company=(Long)session.getAttribute("companyId");String type=req.getPathInfo()==null?"":req.getPathInfo();
        if(!"/gst".equals(type)&&!"/sales".equals(type)){resp.sendError(404);return;}
        resp.setContentType("text/csv;charset=UTF-8");resp.setHeader("Content-Disposition","attachment; filename=\"vyaparlux-"+type.substring(1)+".csv\"");
        String sql="/gst".equals(type)?"SELECT i.invoice_number,i.invoice_date,COALESCE(c.name,'Walk-in') customer,i.taxable_total,i.cgst_total,i.sgst_total,i.igst_total,(i.cgst_total+i.sgst_total+i.igst_total) total_gst,i.grand_total,i.status FROM invoices i LEFT JOIN customers c ON c.id=i.customer_id WHERE i.company_id=? AND i.status<>'CANCELLED' ORDER BY i.invoice_date,i.invoice_number":"SELECT DATE_FORMAT(invoice_date,'%Y-%m') period,COUNT(*) invoice_count,SUM(taxable_total) taxable_sales,SUM(cgst_total) cgst,SUM(sgst_total) sgst,SUM(igst_total) igst,SUM(grand_total) revenue FROM invoices WHERE company_id=? AND status<>'CANCELLED' GROUP BY period ORDER BY period";
        try(Connection c=DBConnection.getConnection();PreparedStatement s=c.prepareStatement(sql)){s.setLong(1,company);try(ResultSet r=s.executeQuery()){ResultSetMetaData md=r.getMetaData();PrintWriter w=resp.getWriter();for(int i=1;i<=md.getColumnCount();i++){if(i>1)w.print(',');w.print(csv(md.getColumnLabel(i)));}w.println();while(r.next()){for(int i=1;i<=md.getColumnCount();i++){if(i>1)w.print(',');w.print(csv(r.getString(i)));}w.println();}w.flush();}}catch(SQLException e){throw new IOException("Could not export report",e);}
    }
    private String csv(String s){if(s==null)return "";return "\""+s.replace("\"","\"\"")+"\"";}
}
