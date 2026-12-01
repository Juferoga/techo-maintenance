package co.techo.maintenance.shared;

import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class TransactionalUnitOfWork implements UnitOfWork {

    private final TransactionTemplate writing;
    private final TransactionTemplate reading;

    public TransactionalUnitOfWork(PlatformTransactionManager transactionManager) {
        this.writing = new TransactionTemplate(transactionManager);
        this.reading = new TransactionTemplate(transactionManager);
        this.reading.setReadOnly(true);
    }

    @Override
    public <T> T execute(Supplier<T> work) {
        return writing.execute(status -> work.get());
    }

    @Override
    public <T> T read(Supplier<T> query) {
        return reading.execute(status -> query.get());
    }
}
