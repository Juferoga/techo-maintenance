package co.techo.maintenance.shared;

import java.util.function.Supplier;

public interface UnitOfWork {

    <T> T execute(Supplier<T> work);

    <T> T read(Supplier<T> query);
}
