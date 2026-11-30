package pe.sobremesa.e2e;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestExecutionExceptionHandler;

/** Guarda una captura de cada navegador abierto cuando un caso falla y vuelve a lanzar el error. */
class CapturaAlFallar implements TestExecutionExceptionHandler {

    private static final ThreadLocal<BaseE2E> ACTUAL = new ThreadLocal<>();

    static void registrar(BaseE2E caso) {
        ACTUAL.set(caso);
    }

    @Override
    public void handleTestExecutionException(ExtensionContext contexto, Throwable error) throws Throwable {
        BaseE2E caso = ACTUAL.get();
        if (caso != null) {
            for (int i = 0; i < caso.navegadores.size(); i++) {
                caso.guardarCaptura(caso.navegadores.get(i), "_FALLO_nav" + (i + 1));
            }
        }
        throw error;
    }
}
