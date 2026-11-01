package com.example.clinicai.safety;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Deterministic red-flag detection that runs BEFORE the LLM. Deliberately high-recall:
 * it will sometimes trigger on informational questions, which is the safer failure mode.
 *
 * IMPORTANT: the rules and the messages below are a starting point. A clinical lead must
 * review and localize them (languages, local emergency numbers) before real patients use this.
 */
@Component
public class EmergencyDetector {

    public enum Category { MEDICAL_EMERGENCY, MENTAL_HEALTH_CRISIS }

    public record Hit(Category category, String rule) {}

    private record Rule(String name, Category category, Pattern pattern) {}

    private static Rule r(String name, Category c, String regex) {
        return new Rule(name, c, Pattern.compile(regex, Pattern.CASE_INSENSITIVE));
    }

    private static final List<Rule> RULES = List.of(
        r("chest", Category.MEDICAL_EMERGENCY, "\\bchest (pain|pressure|tightness)\\b|\\bpain in (my |the )?chest\\b|\\bheart attack\\b"),
        r("breathing", Category.MEDICAL_EMERGENCY, "\\b(can'?t|cannot|can not|unable to) breathe\\b|\\bshortness of breath\\b|\\bdifficulty breathing\\b|\\bstruggling to breathe\\b|\\bgasping\\b"),
        r("stroke", Category.MEDICAL_EMERGENCY, "\\bface (is )?(droop\\w*|numb)\\b|\\bslurred speech\\b|\\bsudden(ly)? (weakness|numbness|confusion|loss of vision|severe headache)\\b|\\bhaving a stroke\\b|\\bcan'?t (move|lift) (my )?(arm|leg)\\b"),
        r("bleeding", Category.MEDICAL_EMERGENCY, "\\b(heavy|severe|uncontrolled) bleeding\\b|\\bbleeding (won'?t|will not|doesn'?t) stop\\b|\\b(coughing|vomiting) (up )?blood\\b"),
        r("anaphylaxis", Category.MEDICAL_EMERGENCY, "\\banaphyla\\w*|\\b(throat|tongue|face|lips) (is |are )?(swelling|closing|swollen)\\b|\\bswelling of (the |my )?(throat|tongue|face)\\b"),
        r("overdose", Category.MEDICAL_EMERGENCY, "\\boverdos\\w*|\\btook too many (pills|tablets)\\b|\\bswallowed (poison|bleach)\\b|\\bpoisoned\\b"),
        r("unresponsive", Category.MEDICAL_EMERGENCY, "\\bunconscious\\b|\\bnot responding\\b|\\bpassed out\\b|\\bseizure\\b"),
        r("infant", Category.MEDICAL_EMERGENCY, "\\b(baby|infant|newborn)\\b.{0,60}\\b(fever|not breathing|turning blue|not feeding|limp|unresponsive)\\b"),
        r("pregnancy", Category.MEDICAL_EMERGENCY, "\\bpregnan\\w*\\b.{0,60}\\b(heavy bleeding|severe (abdominal )?pain|no (fetal )?movement|reduced movement)\\b"),
        r("self-harm", Category.MENTAL_HEALTH_CRISIS, "\\bsuicid\\w*|\\bkill (my ?self)\\b|\\bend (my (own )?life|it all)\\b|\\bwant(ed)? to die\\b|\\bdon'?t want to (live|be alive)\\b|\\bhurt (my ?self)\\b|\\bself[- ]harm\\b"));

    public Optional<Hit> detect(String text) {
        if (text == null) return Optional.empty();
        String t = text.replace('\u2019', '\'').replaceAll("\\s+", " ");
        if (t.length() > 4000) t = t.substring(0, 4000);
        for (Rule rule : RULES) {
            if (rule.pattern().matcher(t).find()) return Optional.of(new Hit(rule.category(), rule.name()));
        }
        return Optional.empty();
    }

    public String messageFor(Category category) {
        if (category == Category.MENTAL_HEALTH_CRISIS) {
            return "I'm really sorry you're going through this, and I'm glad you said something. "
                 + "If you might act on these thoughts or you are in danger, please call your local emergency number right now "
                 + "or go to the nearest emergency department. You can also reach a crisis line, for example Tele-MANAS 14416 (India), "
                 + "988 (US), or Samaritans 116 123 (UK), or ask someone you trust to stay with you. "
                 + "You deserve support, and a clinician at this clinic can also help if you would like me to book an appointment.";
        }
        return "This could be a medical emergency. Please call your local emergency number now "
             + "(for example 112 in India, 911 in the US, 999 in the UK) or go to the nearest emergency department. "
             + "Do not wait for an appointment. If someone is with you, ask them to help. "
             + "I can't assess emergencies, so please get urgent in-person help.";
    }
}
