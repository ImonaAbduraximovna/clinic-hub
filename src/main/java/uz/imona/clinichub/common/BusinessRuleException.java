package uz.imona.clinichub.common;

/** The request breaks a clinic rule: outside working hours, illegal status change, overpayment. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
