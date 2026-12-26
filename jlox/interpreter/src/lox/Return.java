package lox;

/**
 * Unwinds the Java call stack from a Lox {@code return} statement back to
 * {@link LoxFunction#call}.
 *
 * <p>
 * It is used for control flow, not to report an error, so suppression and stack
 * trace capture are disabled.
 */
public class Return extends RuntimeException {

    /** The returned value; {@code null} represents {@code nil}. */
    final Object value;

    /**
     * @param value the value being returned
     */
    Return(Object value) {
        super(null, null, false, false);
        this.value = value;
    }
}