package com.vyaparlux.servlet;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.vyaparlux.util.DBConnection;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import javax.imageio.ImageIO;

/** Generates an authenticated UPI QR for the invoice balance selected in Payment Tracking. */
@WebServlet("/qr/payment")
public class PaymentQrServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        HttpSession session=req.getSession(false);
        if(session==null||session.getAttribute("companyId")==null){resp.sendError(401);return;}
        long company=(Long)session.getAttribute("companyId");
        long invoiceId;
        BigDecimal paid;
        String status=req.getParameter("status");
        try { invoiceId=Long.parseLong(req.getParameter("invoiceId"));paid=new BigDecimal(req.getParameter("paidAmount")).setScale(2,RoundingMode.HALF_UP); }
        catch(Exception ex){resp.sendError(400,"Invalid invoice or amount");return;}
        if(!"UNPAID".equals(status)&&!"PARTIALLY_PAID".equals(status)){resp.sendError(400,"No payment QR is needed for a paid invoice");return;}
        try(Connection c=DBConnection.getConnection();PreparedStatement s=c.prepareStatement("SELECT i.grand_total,i.status,co.company_name,co.upi_id FROM invoices i JOIN companies co ON co.id=i.company_id WHERE i.id=? AND i.company_id=?")){
            s.setLong(1,invoiceId);s.setLong(2,company);
            try(ResultSet r=s.executeQuery()){
                if(!r.next()){resp.sendError(404,"Invoice not found");return;}
                BigDecimal total=r.getBigDecimal("grand_total");String invoiceStatus=r.getString("status"),upi=r.getString("upi_id"),name=r.getString("company_name");
                if("CANCELLED".equals(invoiceStatus)||"DRAFT".equals(invoiceStatus)){resp.sendError(409,"This invoice cannot accept a payment");return;}
                if(upi==null||upi.isBlank()){resp.sendError(409,"Add a UPI ID in Company Settings to display payment QR codes");return;}
                if("UNPAID".equals(status))paid=BigDecimal.ZERO.setScale(2);
                else if(paid.signum()<=0||paid.compareTo(total)>=0){resp.sendError(400,"Partial payment must be between zero and the invoice total");return;}
                BigDecimal balance=total.subtract(paid).setScale(2,RoundingMode.HALF_UP);
                if(balance.signum()<=0){resp.sendError(400,"No balance remains to pay");return;}
                String ref=req.getParameter("invoiceId");
                String payload="upi://pay?pa="+encode(upi)+"&pn="+encode(name)+"&am="+balance.toPlainString()+"&cu=INR&tn="+encode("Invoice "+ref);
                try{
                    BitMatrix matrix=new MultiFormatWriter().encode(payload,BarcodeFormat.QR_CODE,240,240,Map.of(EncodeHintType.MARGIN,2));
                    BufferedImage image=new BufferedImage(matrix.getWidth(),matrix.getHeight(),BufferedImage.TYPE_INT_RGB);
                    for(int y=0;y<matrix.getHeight();y++)for(int x=0;x<matrix.getWidth();x++)image.setRGB(x,y,matrix.get(x,y)?0x21304A:0xFFFFFF);
                    resp.setContentType("image/png");resp.setHeader("Cache-Control","private, no-store");ImageIO.write(image,"PNG",resp.getOutputStream());
                }catch(Exception ex){throw new IOException("Could not create payment QR",ex);}
            }
        }catch(SQLException e){throw new IOException("Unable to load invoice payment details",e);}
    }
    private String encode(String value){return URLEncoder.encode(value,StandardCharsets.UTF_8);}
}
