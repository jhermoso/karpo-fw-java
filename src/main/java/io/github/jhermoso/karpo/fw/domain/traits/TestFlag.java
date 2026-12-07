package io.github.jhermoso.karpo.fw.domain.traits;

/** La marca de datos de prueba de un agregado. Nace sin marcar: son datos reales. */
public final class TestFlag {

    private boolean test;

    /** Una marca sin poner. */
    public TestFlag() {
    }

    /** Reconstruye la marca desde la persistencia. */
    public static TestFlag restored(boolean test) {
        TestFlag flag = new TestFlag();
        flag.test = test;
        return flag;
    }

    /** Dice si el agregado son datos de prueba. */
    public boolean isTest() {
        return test;
    }

    /** Marca el agregado como datos de prueba. */
    public void markAsTest() {
        test = true;
    }

    /** Quita la marca: el agregado vuelve a ser un dato real. */
    public void unmarkAsTest() {
        test = false;
    }

    /** Pone o quita la marca. */
    public void setTest(boolean test) {
        this.test = test;
    }
}
