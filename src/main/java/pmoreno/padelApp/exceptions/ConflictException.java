package pmoreno.padelApp.exceptions;

public class ConflictException extends RuntimeException{
    private final ProblemType type;
    
    public  ConflictException(String message) {
        this(message, null);
    }

    // Con type, para los conflictos que el frontend tiene que distinguir de los demás
    public ConflictException(String message, ProblemType type) {
        super(message);
        this.type = type;
    }

    // null si es un conflicto sin tipo propio
    public ProblemType getType() {
        return type;
    }
}
