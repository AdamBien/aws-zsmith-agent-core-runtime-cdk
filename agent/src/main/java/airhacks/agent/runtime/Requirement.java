package airhacks.agent.runtime;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/// Generated from the capability spec in [airhacks.agent.runtime] — do not edit.
/// Marks the boundary method or test that realizes the given requirement statements.
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Requirement {

    /// One constant per statement id in the spec's `## Requirements`.
    enum Rn {
        /// When an invocation is received, the BC shall answer with the current instant in UTC.
        R1_1("R1.1", "When an invocation is received, the BC shall answer with the current instant in UTC."),
        /// The BC shall read the current instant from a tool, never from the model.
        R1_2("R1.2", "The BC shall read the current instant from a tool, never from the model."),
        /// If the invocation prompt is malformed or unrelated to time, then the BC shall still answer with the current time.
        R1_3("R1.3", "If the invocation prompt is malformed or unrelated to time, then the BC shall still answer with the current time."),
        /// The BC shall represent the instant in ISO-8601 format.
        R1_4("R1.4", "The BC shall represent the instant in ISO-8601 format."),
        /// When health is checked, the BC shall report healthy.
        R2_1("R2.1", "When health is checked, the BC shall report healthy.");

        private final String id;
        private final String statement;

        Rn(String id, String statement) {
            this.id = id;
            this.statement = statement;
        }

        public String statement() {
            return statement;
        }

        @Override
        public String toString() {
            return id;
        }
    }

    Rn[] value();
}
