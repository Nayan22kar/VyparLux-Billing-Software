/*
 * Default WhatsApp message template.
 * Placeholders are filled from the selected customer/invoice. The dialog copies
 * this result into an editable field for that send only; edits do not change
 * this default file or other customers' messages.
 */
window.VyaparLuxWhatsAppTemplate = {
  render(values = {}) {
    const invoiceBlock = values.invoiceNumber ? [
      '🧾 *YOUR INVOICE IS READY!*',
      '',
      'Please find your invoice details below:',
      '',
      '━━━━━━━━━━━━━━━━━━',
      '📋 *INVOICE SUMMARY*',
      '',
      `🔹 Invoice No: ${values.invoiceNumber}`,
      `📅 Invoice Date: ${values.invoiceDate}`,
      `👤 Customer: ${values.customerName}`,
      `💰 Grand Total: *${values.grandTotal}*`,
      `💳 Payment Status: ${values.paymentStatus}`,
      `✅ Amount Paid: ${values.amountPaid}`,
      `🧮 Balance Due: ${values.balanceDue}`,
      '━━━━━━━━━━━━━━━━━━',
      '',
      values.pdfAttached
        ? '📎 *Your invoice PDF is attached with this message.*'
        : '📎 Your invoice PDF is ready. Attach the downloaded PDF before sending this message.',
      '',
      'Please download and keep it for your future reference.',
      ''
    ].join('\n') : '';

    const paymentMessage = values.balanceDueValue <= 0
      ? 'Your invoice is paid in full. Thank you!'
      : `${values.balanceDue} is pending.${values.upiId ? ` You may pay by UPI to ${values.upiId}.` : ''} If you have already completed payment, kindly ignore this reminder.`;

    const template = [
      '🙏 *Dear {{Customer_Name}},*',
      '',
      'Greetings from *{{Business_Name}}!* 😊',
      '',
      'Thank you for choosing us and for your valuable business. We truly appreciate your trust and support.',
      '',
      '{{Invoice_Block}}',
      '{{Payment_Block}}',
      '',
      '🙏 Thank you for shopping with us!',
      '',
      'We look forward to serving you again.',
      '',
      '*Warm Regards,*',
      '✨ *{{Business_Name}}*',
      '📞 {{Business_Contact}}',
      '',
      '❤️ *Thank you for your continued support!*'
    ].join('\n');

    const map = {
      Customer_Name: values.customerName || 'Customer',
      Business_Name: values.businessName || 'VyaparLux',
      Business_Contact: values.businessContact || 'Contact us anytime',
      Invoice_Block: invoiceBlock,
      Payment_Block: values.invoiceNumber ? `💳 *Payment Information*\n${paymentMessage}\n` : ''
    };
    return template.replace(/\{\{([A-Za-z_]+)\}\}/g, (_, key) => map[key] ?? '');
  }
};
