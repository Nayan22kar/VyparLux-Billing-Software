package com.vyaparlux.servlet;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.common.BitMatrix;
import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import com.vyaparlux.util.DBConnection;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.*;
import javax.imageio.ImageIO;

/** Print-ready invoice, arranged to follow the supplied single-page invoice reference. */
@WebServlet("/pdf/*")
public class InvoicePdfServlet extends HttpServlet {
    private static final Color INK=new Color(33,33,33), MUTED=new Color(111,119,134), RULE=new Color(42,42,42), HEAD=new Color(224,224,224), SOFT=new Color(246,242,251), BRAND=new Color(87,53,164);

    @Override protected void doGet(HttpServletRequest req,HttpServletResponse resp)throws IOException {
        HttpSession session=req.getSession(false);
        if(session==null||session.getAttribute("companyId")==null){resp.sendError(401);return;}
        long company=(Long)session.getAttribute("companyId");
        String raw=req.getPathInfo()==null?"":req.getPathInfo().replace("/","");long invoiceId;
        try{invoiceId=Long.parseLong(raw);}catch(NumberFormatException e){resp.sendError(400,"Invalid invoice id");return;}
        try(Connection c=DBConnection.getConnection()){
            Map<String,Object> inv=invoice(c,company,invoiceId);if(inv==null){resp.sendError(404,"Invoice not found");return;}
            String disposition="true".equalsIgnoreCase(req.getParameter("inline"))?"inline":"attachment";
            resp.setContentType("application/pdf");resp.setHeader("Cache-Control","private, no-store");
            resp.setHeader("Content-Disposition",disposition+"; filename=\"invoice-"+safeFilename(text(inv,"invoice_number","invoice"))+".pdf\"");
            Document doc=new Document(PageSize.A4,42,42,36,42);PdfWriter writer=PdfWriter.getInstance(doc,resp.getOutputStream());writer.setPageEvent(new Footer());doc.open();
            businessHeader(doc,inv);customerAndInvoice(doc,inv);items(doc,c,invoiceId);amountAndTotal(doc,inv);qrAndSignature(doc,inv);terms(doc,inv);doc.close();
        }catch(SQLException|DocumentException e){throw new IOException("Could not generate invoice PDF",e);}
    }

    private void businessHeader(Document doc,Map<String,Object> inv)throws DocumentException,IOException{
        String logo=text(inv,"logo_path","");if(!logo.isBlank()&&new File(logo).isFile()){try{Image image=Image.getInstance(logo);image.scaleToFit(62,45);image.setAlignment(Image.ALIGN_CENTER);doc.add(image);}catch(Exception ignored){}}
        Paragraph name=new Paragraph(text(inv,"company_name","VyaparLux Business"),font(21,Font.BOLD,INK));name.setAlignment(Element.ALIGN_CENTER);name.setSpacingBefore(1);doc.add(name);
        String gst=text(inv,"gstin","");if(gst.isBlank())gst="Optional";
        Paragraph gstin=new Paragraph("GSTIN: "+gst,font(9,Font.NORMAL,INK));gstin.setAlignment(Element.ALIGN_CENTER);gstin.setSpacingAfter(2);doc.add(gstin);
        String contact=join("  ·  ",text(inv,"mobile",""),text(inv,"email",""));
        if(!contact.isBlank()){Paragraph p=new Paragraph("Contact: "+contact,font(9,Font.NORMAL,INK));p.setAlignment(Element.ALIGN_CENTER);p.setSpacingAfter(2);doc.add(p);}
        String address=join(", ",text(inv,"address",""),text(inv,"city",""),text(inv,"state",""),text(inv,"pin_code",""));
        if(!address.isBlank()){Paragraph p=new Paragraph(address,font(9,Font.NORMAL,INK));p.setAlignment(Element.ALIGN_CENTER);p.setSpacingAfter(3);doc.add(p);}
        PdfPTable rule=new PdfPTable(1);rule.setWidthPercentage(100);rule.setSpacingBefore(7);rule.setSpacingAfter(14);PdfPCell line=new PdfPCell(new Phrase(" "));line.setFixedHeight(1.4f);line.setBackgroundColor(RULE);line.setBorder(Rectangle.NO_BORDER);rule.addCell(line);doc.add(rule);
    }

    private void customerAndInvoice(Document doc,Map<String,Object> inv)throws DocumentException{
        PdfPTable info=new PdfPTable(new float[]{1.35f,1});info.setWidthPercentage(100);info.setSpacingAfter(13);
        PdfPCell customer=plainCell();customer.setPadding(2);customer.addElement(new Paragraph("INVOICE TO:",font(9,Font.BOLD,MUTED)));customer.addElement(new Paragraph(text(inv,"customer_name","Walk-in customer"),font(12,Font.BOLD,INK)));
        addLine(customer,"Phone",text(inv,"customer_mobile",""));addLine(customer,"Address",text(inv,"customer_address",""));addLine(customer,"GSTIN",text(inv,"customer_gstin",""));info.addCell(customer);
        PdfPCell details=plainCell();details.setPadding(2);details.setHorizontalAlignment(Element.ALIGN_RIGHT);details.setVerticalAlignment(Element.ALIGN_TOP);
        rightLine(details,"Invoice No: "+text(inv,"invoice_number",""));rightLine(details,"Date: "+formatDate(inv.get("invoice_date")));String due=text(inv,"due_date","");if(!due.isBlank())rightLine(details,"Due Date: "+formatDate(inv.get("due_date")));
        info.addCell(details);doc.add(info);
    }

    private void items(Document doc,Connection c,long invoiceId)throws SQLException,DocumentException{
        PdfPTable table=new PdfPTable(new float[]{.75f,3.05f,.85f,1.1f,1.2f});table.setWidthPercentage(100);table.setHeaderRows(1);table.setWidths(new float[]{.75f,3.05f,.85f,1.1f,1.2f});
        for(String h:new String[]{"S.No.","Product","Qty","Rate","Amount"}){PdfPCell cell=new PdfPCell(new Phrase(h,font(9,Font.BOLD,INK)));cell.setBackgroundColor(HEAD);cell.setPadding(8);cell.setBorderColor(new Color(205,205,205));table.addCell(cell);}
        try(PreparedStatement s=c.prepareStatement("SELECT product_name,hsn_sac,quantity,unit,rate,discount,gst_rate,line_total FROM invoice_items WHERE invoice_id=? ORDER BY id")){s.setLong(1,invoiceId);try(ResultSet r=s.executeQuery()){int n=0;while(r.next()){String product=r.getString("product_name");String hsn=r.getString("hsn_sac");String secondary=(hsn==null||hsn.isBlank()?"":"HSN/SAC: "+hsn)+((r.getBigDecimal("gst_rate").signum()>0)?"   GST "+r.getBigDecimal("gst_rate").stripTrailingZeros().toPlainString()+"%":"")+(r.getBigDecimal("discount").signum()>0?"   Discount: ₹"+money(r.getBigDecimal("discount")):"");String[] values={Integer.toString(++n),product+(secondary.isBlank()?"":"\n"+secondary),r.getBigDecimal("quantity").stripTrailingZeros().toPlainString()+" "+Objects.toString(r.getString("unit"),""),money(r.getBigDecimal("rate")),money(r.getBigDecimal("line_total"))};for(int i=0;i<values.length;i++){PdfPCell cell=new PdfPCell(new Phrase(values[i],font(9,Font.NORMAL,INK)));cell.setPadding(7);cell.setBorder(Rectangle.BOTTOM);cell.setBorderColor(new Color(185,185,185));if(i==4)cell.setHorizontalAlignment(Element.ALIGN_RIGHT);table.addCell(cell);}}}}
        doc.add(table);
    }

    private void amountAndTotal(Document doc,Map<String,Object> inv)throws DocumentException{
        PdfPTable row=new PdfPTable(new float[]{1.55f,1});row.setWidthPercentage(100);row.setSpacingBefore(15);row.setSpacingAfter(10);
        PdfPCell words=plainCell();words.setPadding(1);words.addElement(new Paragraph("AMOUNT IN WORDS",font(9,Font.BOLD,MUTED)));Paragraph amountWords=new Paragraph(words((BigDecimal)inv.get("grand_total")),font(9,Font.BOLD,INK));amountWords.setSpacingBefore(5);words.addElement(amountWords);row.addCell(words);
        PdfPCell totals=plainCell();totals.setPadding(1);totalLine(totals,"Subtotal",inv.get("subtotal"));totalLine(totals,"Discount",inv.get("discount_total"));totalLine(totals,"Taxable Amount",inv.get("taxable_total"));
        if(nonzero(inv,"cgst_total"))totalLine(totals,"CGST",inv.get("cgst_total"));if(nonzero(inv,"sgst_total"))totalLine(totals,"SGST",inv.get("sgst_total"));if(nonzero(inv,"igst_total"))totalLine(totals,"IGST",inv.get("igst_total"));if(nonzero(inv,"other_charges"))totalLine(totals,"Other Charges",inv.get("other_charges"));
        PdfPTable grand=new PdfPTable(new float[]{1,1});grand.setWidthPercentage(100);grand.setSpacingBefore(5);PdfPCell label=new PdfPCell(new Phrase("GRAND TOTAL",font(10,Font.BOLD,INK))),value=new PdfPCell(new Phrase("₹"+money((BigDecimal)inv.get("grand_total")),font(12,Font.BOLD,INK)));for(PdfPCell p:new PdfPCell[]{label,value}){p.setBorder(Rectangle.NO_BORDER);p.setPadding(3);}label.setHorizontalAlignment(Element.ALIGN_RIGHT);value.setHorizontalAlignment(Element.ALIGN_RIGHT);grand.addCell(label);grand.addCell(value);totals.addElement(grand);row.addCell(totals);doc.add(row);
    }

    private void qrAndSignature(Document doc,Map<String,Object> inv)throws DocumentException{
        PdfPTable row=new PdfPTable(new float[]{1,1});row.setWidthPercentage(100);row.setSpacingBefore(16);row.setKeepTogether(true);
        PdfPCell left=plainCell();left.setPadding(0);String upi=text(inv,"upi_id","");BigDecimal due=((BigDecimal)inv.get("grand_total")).subtract((BigDecimal)inv.get("amount_paid")).max(BigDecimal.ZERO).setScale(2,RoundingMode.HALF_UP);if(!upi.isBlank()&&due.signum()>0){Paragraph label=new Paragraph("SCAN PAYMENT QR  ·  ₹"+money(due),font(9,Font.BOLD,MUTED));label.setSpacingAfter(4);left.addElement(label);String payload="upi://pay?pa="+enc(upi)+"&pn="+enc(text(inv,"company_name","Business"))+"&am="+money(due)+"&cu=INR&tn="+enc("Invoice "+inv.get("invoice_number"));try{BitMatrix matrix=new MultiFormatWriter().encode(payload,BarcodeFormat.QR_CODE,175,175,Map.of(EncodeHintType.MARGIN,1));BufferedImage data=new BufferedImage(matrix.getWidth(),matrix.getHeight(),BufferedImage.TYPE_INT_RGB);for(int y=0;y<matrix.getHeight();y++)for(int x=0;x<matrix.getWidth();x++)data.setRGB(x,y,matrix.get(x,y)?0x111111:0xFFFFFF);ByteArrayOutputStream bytes=new ByteArrayOutputStream();ImageIO.write(data,"PNG",bytes);Image qr=Image.getInstance(bytes.toByteArray());qr.scaleAbsolute(100,100);left.addElement(qr);left.addElement(new Paragraph("QR preparation is not proof of payment.",font(7,Font.NORMAL,MUTED)));}catch(Exception e){left.addElement(new Paragraph("UPI ID: "+upi,font(8,Font.NORMAL,INK)));}}else if(due.signum()<=0)left.addElement(new Paragraph("PAID IN FULL",font(9,Font.BOLD,BRAND)));row.addCell(left);
        PdfPCell sign=plainCell();sign.setPadding(0);sign.setVerticalAlignment(Element.ALIGN_BOTTOM);sign.setHorizontalAlignment(Element.ALIGN_RIGHT);String signature=text(inv,"signature_path","");if(!signature.isBlank()&&new File(signature).isFile())try{Image image=Image.getInstance(signature);image.scaleToFit(115,55);image.setAlignment(Image.ALIGN_RIGHT);sign.addElement(image);}catch(Exception ignored){}Paragraph auth=new Paragraph("AUTHORIZED SIGNATURE",font(9,Font.BOLD,MUTED));auth.setAlignment(Element.ALIGN_RIGHT);auth.setSpacingBefore(70);sign.addElement(auth);Paragraph company=new Paragraph(text(inv,"company_name",""),font(8,Font.NORMAL,INK));company.setAlignment(Element.ALIGN_RIGHT);sign.addElement(company);row.addCell(sign);doc.add(row);
    }

    private void terms(Document doc,Map<String,Object> inv)throws DocumentException{String bank=text(inv,"bank_details","");if(!bank.isBlank())doc.add(new Paragraph("Payment details: "+bank+"   IFSC: "+text(inv,"ifsc","--"),font(8,Font.NORMAL,MUTED)));String terms=text(inv,"terms","");if(!terms.isBlank())doc.add(new Paragraph("Terms & conditions: "+terms,font(8,Font.NORMAL,MUTED)));String footer=text(inv,"footer","");if(!footer.isBlank()){Paragraph p=new Paragraph(footer,font(8,Font.ITALIC,MUTED));p.setAlignment(Element.ALIGN_CENTER);doc.add(p);}}

    private Map<String,Object> invoice(Connection c,long company,long id)throws SQLException{String sql="SELECT i.*,c.name customer_name,c.address customer_address,c.mobile customer_mobile,c.gstin customer_gstin,co.company_name,co.gstin,co.address,co.city,co.state,co.pin_code,co.mobile,co.email,co.upi_id,co.bank_details,co.ifsc,co.terms,co.footer,co.logo_path,co.signature_path FROM invoices i LEFT JOIN customers c ON c.id=i.customer_id JOIN companies co ON co.id=i.company_id WHERE i.id=? AND i.company_id=?";try(PreparedStatement s=c.prepareStatement(sql)){s.setLong(1,id);s.setLong(2,company);try(ResultSet r=s.executeQuery()){if(!r.next())return null;Map<String,Object> m=new HashMap<>();ResultSetMetaData d=r.getMetaData();for(int i=1;i<=d.getColumnCount();i++)m.put(d.getColumnLabel(i),r.getObject(i));return m;}}}
    private static class Footer extends PdfPageEventHelper{@Override public void onEndPage(PdfWriter w,Document d){PdfContentByte cb=w.getDirectContent();cb.saveState();cb.setColorStroke(new Color(225,225,225));cb.moveTo(d.left(),d.bottom()-13);cb.lineTo(d.right(),d.bottom()-13);cb.stroke();ColumnText.showTextAligned(cb,Element.ALIGN_LEFT,new Phrase("VyaparLux",font(7,Font.NORMAL,MUTED)),d.left(),d.bottom()-25,0);ColumnText.showTextAligned(cb,Element.ALIGN_RIGHT,new Phrase("Page "+w.getPageNumber(),font(7,Font.NORMAL,MUTED)),d.right(),d.bottom()-25,0);cb.restoreState();}}
    private static Font font(float size,int style,Color color){try{String path=System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win")?"C:/Windows/Fonts/arial.ttf":"/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf";if(new File(path).isFile())return new Font(BaseFont.createFont(path,BaseFont.IDENTITY_H,BaseFont.EMBEDDED),size,style,color);}catch(Exception ignored){}return new Font(Font.HELVETICA,size,style,color);}
    private static PdfPCell plainCell(){PdfPCell c=new PdfPCell();c.setBorder(Rectangle.NO_BORDER);return c;}
    private static void addLine(PdfPCell cell,String label,String value){if(value!=null&&!value.isBlank()){Paragraph p=new Paragraph(label+": "+value,font(9,Font.NORMAL,INK));p.setSpacingBefore(2);cell.addElement(p);}}
    private static void rightLine(PdfPCell cell,String text){Paragraph p=new Paragraph(text,font(9,Font.NORMAL,INK));p.setAlignment(Element.ALIGN_RIGHT);p.setSpacingAfter(2);cell.addElement(p);}
    private static void totalLine(PdfPCell cell,String label,Object value){Paragraph p=new Paragraph();p.setAlignment(Element.ALIGN_RIGHT);p.setSpacingAfter(1);p.add(new Chunk(label+"   ",font(8,Font.NORMAL,MUTED)));p.add(new Chunk("₹"+money((BigDecimal)value),font(8,Font.NORMAL,INK)));cell.addElement(p);}
    private static boolean nonzero(Map<String,Object> m,String key){Object v=m.get(key);return v instanceof BigDecimal b&&b.signum()!=0;}
    private static String text(Map<String,Object> m,String key,String fallback){Object v=m.get(key);return v==null||v.toString().isBlank()?fallback:v.toString();}
    private static String money(BigDecimal n){return n==null?"0.00":n.setScale(2,RoundingMode.HALF_UP).toPlainString();}
    private static String formatDate(Object value){if(value==null)return "--";try{java.time.LocalDate date=value instanceof java.sql.Date d?d.toLocalDate():java.time.LocalDate.parse(value.toString());return date.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy",Locale.ENGLISH));}catch(Exception ignored){return value.toString();}}
    private static String enc(String s){return URLEncoder.encode(s,StandardCharsets.UTF_8);}
    private static String safeFilename(String value){return value.replaceAll("[^A-Za-z0-9._-]","_");}
    private static String join(String sep,String... values){return Arrays.stream(values).filter(v->v!=null&&!v.isBlank()).reduce((a,b)->a+sep+b).orElse("");}
    private static String words(BigDecimal val){long n=val.setScale(0,RoundingMode.HALF_UP).longValue();if(n==0)return "Zero Rupees Only";String[] one={"","One","Two","Three","Four","Five","Six","Seven","Eight","Nine","Ten","Eleven","Twelve","Thirteen","Fourteen","Fifteen","Sixteen","Seventeen","Eighteen","Nineteen"},ten={"","","Twenty","Thirty","Forty","Fifty","Sixty","Seventy","Eighty","Ninety"};return wordsPart(n,one,ten)+" Rupees Only";}
    private static String wordsPart(long n,String[] one,String[] ten){if(n>=10000000)return wordsPart(n/10000000,one,ten)+" Crore "+wordsPart(n%10000000,one,ten);if(n>=100000)return wordsPart(n/100000,one,ten)+" Lakh "+wordsPart(n%100000,one,ten);if(n>=1000)return wordsPart(n/1000,one,ten)+" Thousand "+wordsPart(n%1000,one,ten);if(n>=100)return one[(int)(n/100)]+" Hundred "+wordsPart(n%100,one,ten);if(n>=20)return ten[(int)(n/10)]+" "+one[(int)(n%10)];return one[(int)n];}
}
