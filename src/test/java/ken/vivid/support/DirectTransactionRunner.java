package ken.vivid.support;

import ken.vivid.application.port.output.TransactionRunner;

import java.util.function.Supplier;

/** Runs the action inline: unit tests have no transaction manager. */
public class DirectTransactionRunner implements TransactionRunner {

    @Override
    public <T> T inTransaction(Supplier<T> action) {
        return action.get();
    }
}
