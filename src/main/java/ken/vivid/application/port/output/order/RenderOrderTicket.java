package ken.vivid.application.port.output.order;

import ken.vivid.domain.entities.article.Article;
import ken.vivid.domain.entities.order.Order;

import java.math.BigDecimal;
import java.util.List;

public interface RenderOrderTicket {
    byte[] render(Order order, List<Article> articles, BigDecimal paidAmount);
}
