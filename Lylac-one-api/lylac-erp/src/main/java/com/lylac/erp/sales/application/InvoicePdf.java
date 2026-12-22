package com.lylac.erp.sales.application;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lylac.erp.common.context.ErpContext;
import com.lylac.erp.common.context.ErpContextHolder;
import com.lylac.erp.organisation.application.OrganisationService;
import com.lylac.erp.organisation.domain.Branch;
import com.lylac.erp.organisation.domain.BusinessSettings;
import com.lylac.erp.sales.domain.CustomerAccount;
import com.lylac.erp.sales.domain.SalesInvoice;
import com.lylac.erp.sales.domain.SalesInvoiceLine;
import com.lylac.erp.sales.domain.SalesPayment;

/** The GST tax invoice as a PDF (plan V6.8): A4 for the office, 80 mm for the counter's thermal printer. */
@Component
public class InvoicePdf {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd MMM yyyy");

	private final SalesService sales;
	private final CustomerService customers;
	private final OrganisationService organisation;

	public InvoicePdf(SalesService sales, CustomerService customers, OrganisationService organisation) {
		this.sales = sales;
		this.customers = customers;
		this.organisation = organisation;
	}

	@Transactional(readOnly = true)
	public byte[] render(Long invoiceId, boolean thermal) {
		ErpContext c = ErpContextHolder.current();
		SalesInvoice inv = sales.get(invoiceId);
		BusinessSettings s = organisation.requireSettings(c.businessId());
		Branch branch = organisation.branch(c.businessId(), inv.getBranchId());
		CustomerAccount customer = customers.get(c.businessId(), inv.getCustomerAccountId());
		Rectangle page = thermal ? new Rectangle(226, 800) : PageSize.A4;
		float margin = thermal ? 8 : 36;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		Document doc = new Document(page, margin, margin, margin, margin);
		PdfWriter.getInstance(doc, out);
		doc.open();
		float base = thermal ? 7 : 9;
		Font normal = FontFactory.getFont(FontFactory.HELVETICA, base);
		Font bold = FontFactory.getFont(FontFactory.HELVETICA_BOLD, base);
		Font title = FontFactory.getFont(FontFactory.HELVETICA_BOLD, base + 4);

		boolean registered = s.getGstin() != null && !s.getGstin().isBlank();
		center(doc, s.getLegalName() == null ? branch.getName() : s.getLegalName(), title);
		center(doc, branch.getName() + (registered ? "  |  GSTIN " + s.getGstin() : ""), normal);
		center(doc, registered ? "TAX INVOICE" : "BILL OF SUPPLY", bold);
		doc.add(new Paragraph(" ", normal));
		doc.add(new Paragraph("Invoice " + inv.getNumber() + "    Date " + inv.getInvoiceDate().format(DAY)
				+ (inv.getOrderId() != null ? "    Online order " + inv.getOrderId() : ""), normal));
		doc.add(new Paragraph("Customer: " + customer.getName()
				+ (customer.getGstin() != null ? "  GSTIN " + customer.getGstin() : "")
				+ "    Place of supply: " + (inv.getPlaceOfSupply() == null ? "-" : inv.getPlaceOfSupply()), normal));
		if (inv.getPrescriberName() != null) {
			doc.add(new Paragraph("Prescribed by " + inv.getPrescriberName()
					+ (inv.getPrescriberRegistration() == null ? "" : " (Reg. " + inv.getPrescriberRegistration() + ")")
					+ " for " + (inv.getPatientName() == null ? "-" : inv.getPatientName()), normal));
		}
		doc.add(new Paragraph(" ", normal));

		PdfPTable t;
		if (thermal) {
			t = new PdfPTable(new float[] { 5, 1.4f, 2.2f });
			header(t, bold, "Item", "Qty", "Amount");
			for (SalesInvoiceLine l : inv.getLines()) {
				cell(t, l.getProductName() + "\nBatch " + l.getBatchNo() + " Exp " + exp(l) + "  GST " + pct(l.getTax().getRate()),
						normal, Element.ALIGN_LEFT);
				cell(t, String.valueOf(l.getQuantity()), normal, Element.ALIGN_RIGHT);
				cell(t, money(l.getTax().total()), normal, Element.ALIGN_RIGHT);
			}
		} else {
			t = new PdfPTable(new float[] { 0.6f, 4, 1.4f, 1.5f, 1.2f, 0.8f, 1.3f, 1.1f, 1.4f, 1.3f, 1.6f });
			header(t, bold, "#", "Item", "HSN", "Batch", "Expiry", "Qty", "MRP", "Disc %", "Taxable", "GST", "Amount");
			for (SalesInvoiceLine l : inv.getLines()) {
				cell(t, String.valueOf(l.getLineNo()), normal, Element.ALIGN_LEFT);
				cell(t, l.getProductName() + (l.getDrugSchedule() == null ? "" : " (Sch. " + l.getDrugSchedule() + ")"),
						normal, Element.ALIGN_LEFT);
				cell(t, l.getTax().getHsnCode() == null ? "-" : l.getTax().getHsnCode(), normal, Element.ALIGN_LEFT);
				cell(t, l.getBatchNo(), normal, Element.ALIGN_LEFT);
				cell(t, exp(l), normal, Element.ALIGN_LEFT);
				cell(t, String.valueOf(l.getQuantity()), normal, Element.ALIGN_RIGHT);
				cell(t, money(l.getMrp()), normal, Element.ALIGN_RIGHT);
				cell(t, pct(l.getDiscountPercent()), normal, Element.ALIGN_RIGHT);
				cell(t, money(l.getTax().getTaxableValue()), normal, Element.ALIGN_RIGHT);
				cell(t, money(l.getTax().tax()) + "\n@" + pct(l.getTax().getRate()), normal, Element.ALIGN_RIGHT);
				cell(t, money(l.getTax().total()), normal, Element.ALIGN_RIGHT);
			}
		}
		t.setWidthPercentage(100);
		doc.add(t);
		doc.add(new Paragraph(" ", normal));

		BigDecimal cgst = BigDecimal.ZERO, sgst = BigDecimal.ZERO, igst = BigDecimal.ZERO, cess = BigDecimal.ZERO;
		for (SalesInvoiceLine l : inv.getLines()) {
			cgst = cgst.add(l.getTax().getCgst());
			sgst = sgst.add(l.getTax().getSgst());
			igst = igst.add(l.getTax().getIgst());
			cess = cess.add(l.getTax().getCess());
		}
		PdfPTable sum = new PdfPTable(new float[] { 3, 1.5f });
		sum.setWidthPercentage(thermal ? 100 : 45);
		sum.setHorizontalAlignment(Element.ALIGN_RIGHT);
		line(sum, "Taxable value", inv.getTaxableTotal(), normal);
		if (igst.signum() != 0) {
			line(sum, "IGST", igst, normal);
		} else {
			line(sum, "CGST", cgst, normal);
			line(sum, "SGST", sgst, normal);
		}
		if (cess.signum() != 0) {
			line(sum, "Cess", cess, normal);
		}
		if (inv.getDiscountTotal().signum() != 0) {
			line(sum, "Discount given (included above)", inv.getDiscountTotal(), normal);
		}
		line(sum, "Round off", inv.getRoundOff(), normal);
		line(sum, "Total (Rs.)", inv.getGrandTotal(), bold);
		doc.add(sum);
		doc.add(new Paragraph(" ", normal));
		StringBuilder paid = new StringBuilder();
		for (SalesPayment p : inv.getPayments()) {
			paid.append(paid.length() == 0 ? "Paid: " : ", ").append(p.getMethod()).append(' ').append(money(p.getAmount()));
		}
		if (paid.length() == 0 && inv.getCreditAmount().signum() > 0) {
			paid.append("Amount due: ").append(money(inv.getCreditAmount()));
		}
		doc.add(new Paragraph(paid.toString(), normal));
		doc.add(new Paragraph(" ", normal));
		center(doc, "Computer-generated invoice. Medicines once sold are returned only as the pharmacy's policy allows.",
				normal);
		doc.close();
		return out.toByteArray();
	}

	private static void center(Document doc, String text, Font f) {
		Paragraph p = new Paragraph(text, f);
		p.setAlignment(Element.ALIGN_CENTER);
		doc.add(p);
	}

	private static void header(PdfPTable t, Font f, String... names) {
		for (String n : names) {
			PdfPCell c = new PdfPCell(new Phrase(n, f));
			c.setBackgroundColor(new Color(235, 235, 235));
			t.addCell(c);
		}
	}

	private static void cell(PdfPTable t, String text, Font f, int align) {
		PdfPCell c = new PdfPCell(new Phrase(text == null ? "" : text, f));
		c.setHorizontalAlignment(align);
		t.addCell(c);
	}

	private static void line(PdfPTable t, String label, BigDecimal v, Font f) {
		PdfPCell a = new PdfPCell(new Phrase(label, f));
		a.setBorder(Rectangle.NO_BORDER);
		PdfPCell b = new PdfPCell(new Phrase(money(v), f));
		b.setBorder(Rectangle.NO_BORDER);
		b.setHorizontalAlignment(Element.ALIGN_RIGHT);
		t.addCell(a);
		t.addCell(b);
	}

	private static String exp(SalesInvoiceLine l) {
		return l.getExpiryDate() == null ? "-" : l.getExpiryDate().format(DateTimeFormatter.ofPattern("MM/yy"));
	}

	private static String money(BigDecimal v) {
		return v == null ? "0.00" : v.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
	}

	private static String pct(BigDecimal v) {
		return v == null ? "0%" : v.stripTrailingZeros().toPlainString() + "%";
	}
}
