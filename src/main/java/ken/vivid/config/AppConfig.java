package ken.vivid.config;

import ken.vivid.application.port.output.article.DeleteArticle;
import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.article.SaveArticle;
import ken.vivid.application.port.output.auth.*;
import ken.vivid.application.port.output.TransactionRunner;
import ken.vivid.application.port.output.event.PublishDomainEvent;
import ken.vivid.application.port.output.notification.LoadNotification;
import ken.vivid.application.port.output.notification.SaveNotification;
import ken.vivid.application.port.output.notification.SendNotificationEmail;
import ken.vivid.application.port.output.notification.SendNotificationSms;
import ken.vivid.application.service.notification.NotificationComposer;
import ken.vivid.application.service.notification.NotificationService;
import ken.vivid.application.port.output.article.LoadArticle;
import ken.vivid.application.port.output.payment.LoadPayment;
import ken.vivid.application.port.output.payment.SavePayment;
import ken.vivid.application.port.output.product.*;
import ken.vivid.application.port.output.product.stock.DebitStock;
import ken.vivid.application.port.output.product.stock.LoadStock;
import ken.vivid.application.port.output.product.stock.SaveStock;
import ken.vivid.application.port.output.product.stock.movement.SaveStockMovement;
import ken.vivid.application.port.output.order.*;
import ken.vivid.application.port.output.serviceprice.DeleteServicePrice;
import ken.vivid.application.port.output.serviceprice.CheckServicePriceUsage;
import ken.vivid.application.port.output.serviceprice.LoadServicePrice;
import ken.vivid.application.port.output.serviceprice.LoadServicePriceCatalog;
import ken.vivid.application.port.output.serviceprice.SaveServicePrice;
import ken.vivid.application.service.ServicePriceService;
import ken.vivid.application.service.article.ArticleService;
import ken.vivid.application.service.article.OrderSynchronizer;
import ken.vivid.application.service.auth.AuthService;
import ken.vivid.application.service.payment.PaymentService;
import ken.vivid.application.service.product.ProductService;
import ken.vivid.application.service.product.StockAllocationPolicy;
import ken.vivid.application.service.product.StockService;
import ken.vivid.application.service.auth.UserService;
import ken.vivid.application.service.order.OrderService;
import ken.vivid.application.service.order.OrderTicketService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

@Configuration
public class AppConfig {

    @Bean
    public AuthService authService(LoadUser loadUser,
                                   SaveUser saveUser,
                                   PasswordEncoder passwordEncoder,
                                   TokenGenerator tokenGenerator,
                                   TokenBlacklist tokenBlacklist,
                                   TransactionRunner transactionRunner,
                                   PublishDomainEvent publishDomainEvent) {
        return new AuthService(loadUser, saveUser, passwordEncoder,
                tokenGenerator, tokenBlacklist, transactionRunner, publishDomainEvent);
    }

    @Bean
    public UserService userService(LoadUser loadUser,
                                   SaveUser saveUser,
                                   DeleteUser deleteUser,
                                   PasswordEncoder passwordEncoder) {
        return new UserService(loadUser, saveUser, deleteUser, passwordEncoder);
    }

    @Bean
    public StockAllocationPolicy stockAllocationPolicy() {
        return new StockAllocationPolicy();
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    @Bean
    public ProductService productService(LoadProduct loadProduct,
                                         SaveProduct saveProduct,
                                         DeleteProduct deleteProduct,
                                         LoadStock loadStock,
                                         Clock clock) {
        return new ProductService(loadProduct, saveProduct, deleteProduct, loadStock, clock);
    }

    @Bean
    public StockService stockService(LoadProduct loadProduct,
                                     LoadStock loadStock,
                                     SaveStock saveStock,
                                     DebitStock debitStock,
                                     SaveProductRegistration saveProductRegistration,
                                     SaveStockMovement saveStockMovement,
                                     StockAllocationPolicy stockAllocationPolicy,
                                     Clock clock,
                                     TransactionRunner transactionRunner) {
        return new StockService(loadProduct, loadStock, saveStock, debitStock, saveProductRegistration,
                saveStockMovement, stockAllocationPolicy, clock, transactionRunner);
    }

    @Bean
    public OrderService orderService(LoadOrder loadOrder, SaveOrder saveOrder, DeleteOrder deleteOrder,
                                    LoadPayment loadPayment, TransactionRunner transactionRunner,
                                    PublishDomainEvent publishDomainEvent, Clock clock) {
        return new OrderService(loadOrder, saveOrder, deleteOrder, loadPayment, transactionRunner,
                publishDomainEvent, clock);
    }

    @Bean
    public PaymentService paymentService(LoadPayment loadPayment, SavePayment savePayment,
                                         LoadOrder loadOrder, SaveOrder saveOrder, Clock clock,
                                         TransactionRunner transactionRunner,
                                         PublishDomainEvent publishDomainEvent) {
        return new PaymentService(loadPayment, savePayment, loadOrder, saveOrder, clock, transactionRunner,
                publishDomainEvent);
    }

    @Bean
    public NotificationComposer notificationComposer() {
        return new NotificationComposer();
    }

    @Bean
    public NotificationService notificationService(LoadUser loadUser, LoadOrder loadOrder,
                                                   LoadArticle loadArticle, LoadPayment loadPayment,
                                                   LoadNotification loadNotification,
                                                   SaveNotification saveNotification,
                                                   SendNotificationEmail sendNotificationEmail,
                                                   SendNotificationSms sendNotificationSms,
                                                   NotificationComposer composer, Clock clock) {
        return new NotificationService(loadUser, loadOrder, loadArticle, loadPayment, loadNotification,
                saveNotification, sendNotificationEmail, sendNotificationSms, composer, clock);
    }

    @Bean
    public OrderTicketService orderTicketService(LoadOrder loadOrder, LoadArticle loadArticle,
                                                 LoadPayment loadPayment, RenderOrderTicket renderOrderTicket) {
        return new OrderTicketService(loadOrder, loadArticle, loadPayment, renderOrderTicket);
    }

    @Bean
    public OrderSynchronizer orderSynchronizer(LoadOrder loadOrder, SaveOrder saveOrder,
                                               LoadArticle loadArticle, LoadPayment loadPayment,
                                               PublishDomainEvent publishDomainEvent, Clock clock) {
        return new OrderSynchronizer(loadOrder, saveOrder, loadArticle, loadPayment, publishDomainEvent, clock);
    }

    @Bean
    public ArticleService articleService(LoadArticle loadArticle,
                                         SaveArticle saveArticle,
                                         DeleteArticle deleteArticle,
                                         LoadOrder loadOrder,
                                         LoadServicePrice loadServicePrice,
                                         OrderSynchronizer orderSynchronizer,
                                         TransactionRunner transactionRunner,
                                         PublishDomainEvent publishDomainEvent,
                                         Clock clock) {
        return new ArticleService(loadArticle, saveArticle, deleteArticle, loadOrder, loadServicePrice,
                orderSynchronizer, transactionRunner, publishDomainEvent, clock);
    }

    @Bean
    public ServicePriceService servicePriceService(LoadServicePriceCatalog loadServicePriceCatalog,
                                                  SaveServicePrice saveServicePrice,
                                                  DeleteServicePrice deleteServicePrice,
                                                  CheckServicePriceUsage checkServicePriceUsage,
                                                  Clock clock) {
        return new ServicePriceService(loadServicePriceCatalog, saveServicePrice, deleteServicePrice,
                checkServicePriceUsage, clock);
    }
}
