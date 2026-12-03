package ken.vivid.adapter.output.pdf;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import ken.vivid.application.port.output.order.RenderOrderTicket;
import ken.vivid.domain.entities.article.Article;
import ken.vivid.domain.entities.order.Order;
import ken.vivid.domain.entities.article.AppliedService;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;

@Component
public class OpenPdfOrderTicketRenderer implements RenderOrderTicket {

    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10);
    private static final Font NORMAL = FontFactory.getFont(FontFactory.HELVETICA, 10);

    @Override
    public byte[] render(Order order, List<Article> articles, BigDecimal paidAmount) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document();
        try {
            PdfWriter.getInstance(document, out);
            document.open();
            document.add(new Paragraph("Order ticket #" + order.getId(), TITLE));
            document.add(new Paragraph("Order date: " + order.getOrderDate(), NORMAL));
            document.add(new Paragraph("Status: " + order.getStatus() + " / Payment: " + order.getPaymentStatus(), NORMAL));
            document.add(new Paragraph(" "));
            document.add(articlesTable(articles));
            document.add(new Paragraph(" "));
            document.add(summary(order, paidAmount));
            document.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Could not generate the order ticket", e);
        }
        return out.toByteArray();
    }

    private PdfPTable articlesTable(List<Article> articles) {
        PdfPTable table = new PdfPTable(new float[]{1f, 3f, 4f, 2f});
        table.setWidthPercentage(100);
        for (String header : List.of("#", "Clothing", "Services", "Price")) {
            table.addCell(cell(header, BOLD));
        }
        int index = 1;
        for (Article article : articles) {
            table.addCell(cell(String.valueOf(index++), NORMAL));
            table.addCell(cell(article.getClothingType().name(), NORMAL));
            table.addCell(cell(servicesOf(article), NORMAL));
            table.addCell(cell(article.getTotalPrice().toPlainString(), NORMAL));
        }
        return table;
    }

    private Paragraph summary(Order order, BigDecimal paidAmount) {
        BigDecimal balance = order.getNetAmountDue().subtract(paidAmount);
        return new Paragraph(
                "Articles total: " + order.getTotalAmount().toPlainString() + "\n"
                        + "Discount: " + order.getDiscountAmount().toPlainString() + "\n"
                        + "Net amount due: " + order.getNetAmountDue().toPlainString() + "\n"
                        + "Paid: " + paidAmount.toPlainString() + "\n"
                        + "Balance: " + balance.toPlainString(), BOLD);
    }

    private String servicesOf(Article article) {
        return article.getServices().stream()
                .map(AppliedService::service)
                .map(Enum::name)
                .reduce((a, b) -> a + ", " + b)
                .orElse("-");
    }

    private com.lowagie.text.pdf.PdfPCell cell(String text, Font font) {
        com.lowagie.text.pdf.PdfPCell cell = new com.lowagie.text.pdf.PdfPCell(new Paragraph(text, font));
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        return cell;
    }
}
