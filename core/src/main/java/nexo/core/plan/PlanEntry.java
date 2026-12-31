package nexo.core.plan;

/**
 * Una línea del plan de inspección — inmutable, con el motivo de la decisión
 * siempre presente (README: "registrar el motivo de cada decisión").
 */
public record PlanEntry(Kind kind, String subject, String reason, String plannedName) {

    public enum Kind { KEEP, RENAME, WARNING }

    public static PlanEntry keep(String subject, String reason) {
        return new PlanEntry(Kind.KEEP, subject, reason, null);
    }

    public static PlanEntry rename(String subject, String reason, String plannedName) {
        return new PlanEntry(Kind.RENAME, subject, reason, plannedName);
    }

    public static PlanEntry warning(String subject, String reason) {
        return new PlanEntry(Kind.WARNING, subject, reason, null);
    }

    @Override
    public String toString() {
        return switch (kind) {
            case KEEP -> String.format("%-7s %-50s %s", "KEEP", subject, reason);
            case RENAME -> String.format("%-7s %-50s %s", "RENAME", subject, reason + " · nombre previsto " + plannedName);
            case WARNING -> String.format("%-7s %-50s %s", "WARN", subject, reason);
        };
    }
}
