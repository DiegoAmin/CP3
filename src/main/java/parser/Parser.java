package parser;

import java.util.HashSet;
import java.util.Set;
import java.util.Vector;

import lexer.Token;

public class Parser {

  private static final Set<String> FIRST_TYPE = Set.of(
      "entero", "int", "float", "flotante", "string", "cadena",
      "boolean", "booleano", "void"
  );

  private static final Set<String> FIRST_CONTROL = Set.of(
      "while", "mientras", "if", "si", "for", "para", "switch"
  );

  private static final Set<String> FIRST_JUMP = Set.of(
      "return", "retornar", "continue", "continuar", "break", "romper"
  );

  private static final Set<String> FIRST_CALL_KEYWORDS = Set.of(
      "print", "imprimir"
  );

  private static final Set<String> FIRST_EXPRESSION_VALUES = Set.of(
      "!", "-", "(", "true", "false", "verdadero", "falso"
  );

  private static final Set<String> FOLLOW_CLASS = Set.of("EOF");

  private static final Set<String> FOLLOW_DECL_VAR_CLASS = Set.of(";");

  private static final Set<String> FOLLOW_DECL_METHOD = union(FIRST_TYPE, Set.of("}"));

  private static final Set<String> FOLLOW_PARAMETERS = Set.of(")");

  private static final Set<String> FOLLOW_BODY = Set.of("}");

  private static final Set<String> FOLLOW_STATEMENT = union(
      FIRST_TYPE, FIRST_CONTROL, FIRST_JUMP, FIRST_CALL_KEYWORDS,
      Set.of("}", "IDENTIFIER")
  );

  private static final Set<String> FOLLOW_EXPRESSION = Set.of(";", ")", ",", ":");

  private static final Set<String> FOLLOW_ASSIGNMENT = Set.of(";");

  @SafeVarargs
  private static Set<String> union(Set<String>... sets) {
    Set<String> result = new HashSet<>();
    for (Set<String> s : sets) result.addAll(s);
    return result;
  }

  private final Vector<Token> tokens;
  private int currentToken;
  private final Vector<String> errors = new Vector<>();

  public Parser(Vector<Token> tokens) {
    this.tokens = tokens;
    this.currentToken = 0;
  }

  private boolean hasMore()     { return currentToken < tokens.size(); }
  private String currentValue() { return hasMore() ? tokens.get(currentToken).getValue() : "EOF"; }
  private String currentType()  { return hasMore() ? tokens.get(currentToken).getType()  : "EOF"; }
  private int    currentLine()  { return hasMore() ? tokens.get(currentToken).getLine()  : -1; }

  private boolean isType(String s) { return FIRST_TYPE.contains(s); }

  private boolean inFirstExpression() {
    if (FIRST_EXPRESSION_VALUES.contains(currentValue())) return true;
    String t = currentType();
    return t.equals("IDENTIFIER")  || t.equals("INTEGER")     || t.equals("OCTAL") ||
           t.equals("HEXADECIMAL") || t.equals("BINARY")      || t.equals("FLOAT") ||
           t.equals("STRING")      || t.equals("CHARACTER");
  }

  private void print(String ruleName, int indent) {
    System.out.print("-".repeat(indent));
    System.out.println(ruleName);
  }

  private void error(String kind, Set<String> followSet) {
    String msg = String.format(
        "Línea %d | Error sintáctico | %s | Token encontrado: '%s' | Recuperación en: %s",
        currentLine(), kind, currentValue(), followSet
    );
    errors.add(msg);
    synchronize(followSet);
  }

  private void synchronize(Set<String> followSet) {
    while (hasMore()) {
      if (followSet.contains(currentValue()) || followSet.contains(currentType())) return;
      currentToken++;
    }
  }

  private boolean matchValue(String expected, Set<String> followSet) {
    if (currentValue().equals(expected)) {
      currentToken++;
      return true;
    }
    error("Se esperaba '" + expected + "', encontrado '" + currentValue() + "'", followSet);
    return false;
  }

  private boolean matchType(String expectedType, Set<String> followSet) {
    if (currentType().equals(expectedType)) {
      currentToken++;
      return true;
    }
    error("Se esperaba tipo " + expectedType + ", encontrado tipo '" + currentType() + "' ('" + currentValue() + "')", followSet);
    return false;
  }

  public void parse() {
    errors.clear();
    rule_clase();
    if (errors.isEmpty()) {
      System.out.println("Parsing completed successfully.");
    } else {
      System.out.println("Parsing completed with " + errors.size() + " error(s):");
      errors.forEach(System.out::println);
    }
  }

  private void rule_clase() {
    print("rule_clase (root)", 0);

    matchValue("class", FOLLOW_CLASS);
    matchType("IDENTIFIER", FOLLOW_CLASS);
    matchValue("{", FOLLOW_CLASS);

    while (hasMore() && isType(currentValue())) {
      if (currentToken + 2 < tokens.size() && tokens.get(currentToken + 2).getValue().equals("(")) {
        rule_declaration_method();
      } else {
        rule_declaration_variable();
        matchValue(";", FOLLOW_DECL_METHOD);
      }
    }

    matchValue("}", FOLLOW_CLASS);
  }

  private void rule_declaration_variable() {
    print("rule_declaration_variable", 1);

    rule_type();

    matchType("IDENTIFIER", union(FOLLOW_DECL_VAR_CLASS, FOLLOW_STATEMENT));

    if (currentValue().equals("=")) {
      currentToken++;
      if (!inFirstExpression()) {
        error("falta expresión después de '='", FOLLOW_EXPRESSION);
      } else {
        rule_expression();
      }
    }
  }

  private void rule_type() {
    if (isType(currentValue())) {
      currentToken++;
    } else {
      error("tipo de dato inválido '" + currentValue() + "'", union(Set.of("IDENTIFIER"), FOLLOW_STATEMENT));
    }
  }

  private void rule_declaration_method() {
    print("rule_declaration_method", 1);

    rule_type();

    matchType("IDENTIFIER", FOLLOW_DECL_METHOD);

    matchValue("(", FOLLOW_PARAMETERS);

    rule_parameters();

    matchValue(")", FOLLOW_DECL_METHOD);

    matchValue("{", FOLLOW_BODY);

    rule_body();

    matchValue("}", FOLLOW_DECL_METHOD);
  }

  private void rule_parameters() {
    print("rule_parameters", 2);
    boolean iterate = !currentValue().equals(")");
    while (iterate) {
      iterate = false;
      rule_type();
      matchType("IDENTIFIER", FOLLOW_PARAMETERS);
      if (currentValue().equals(",")) {
        currentToken++;
        iterate = true;
      }
    }
  }

  private void rule_parameter_values() {
    print("rule_parameter_values", 5);
    boolean iterate = !currentValue().equals(")");
    while (iterate) {
      iterate = false;
      rule_expression();
      if (currentValue().equals(",")) {
        currentToken++;
        iterate = true;
      }
    }
  }

  private void rule_body() {
    print("rule_body", 2);
    while (hasMore() && !currentValue().equals("}")) {
      rule_statement();
    }
  }

  private void rule_statement() {
    print("rule_statement", 3);

    if (!hasMore()) {
      error("fin de archivo inesperado dentro de bloque", FOLLOW_STATEMENT);
      return;
    }

    String val = currentValue();

    if (FIRST_CONTROL.contains(val)) {
      switch (val) {
        case "while", "mientras" -> rule_while();
        case "if", "si"          -> rule_if();
        case "for", "para"       -> rule_for();
        case "switch"            -> rule_switch();
      }
    } else {
      if (val.equals("return") || val.equals("retornar"))         rule_return();
      else if (val.equals("continue") || val.equals("continuar")) rule_continue();
      else if (val.equals("break") || val.equals("romper"))       rule_break();
      else if (isType(val))                                       rule_declaration_variable();
      else if (currentToken + 1 < tokens.size() &&
               tokens.get(currentToken + 1).getValue().equals("(")) rule_call_method();
      else                                                        rule_assignment();

      matchValue(";", FOLLOW_STATEMENT);
    }
  }

  private void rule_call_method() {
    print("rule_call_method", 2);
    if (currentType().equals("IDENTIFIER") || FIRST_CALL_KEYWORDS.contains(currentValue())) {
      currentToken++;
    } else {
      error("se esperaba nombre de método", FOLLOW_EXPRESSION);
    }

    matchValue("(", FOLLOW_PARAMETERS);
    rule_parameter_values();
    matchValue(")", FOLLOW_EXPRESSION);
  }

  private void rule_assignment() {
    print("rule_assignment", 4);
    matchType("IDENTIFIER", FOLLOW_ASSIGNMENT);
    matchValue("=", FOLLOW_EXPRESSION);
    rule_expression();
  }

  private void rule_return() {
    print("rule_return", 2);
    if (currentValue().equals("return") || currentValue().equals("retornar")) {
      currentToken++;
    } else {
      error("se esperaba 'return'/'retornar'", FOLLOW_STATEMENT);
    }
    if (!FOLLOW_EXPRESSION.contains(currentValue())) {
      rule_expression();
    }
  }

  private void rule_while() {
    print("rule_while", 4);
    if (currentValue().equals("while") || currentValue().equals("mientras")) {
      currentToken++;
    } else {
      error("se esperaba 'while'/'mientras'", FOLLOW_STATEMENT);
    }
    matchValue("(", FOLLOW_EXPRESSION);
    rule_expression();
    matchValue(")", FOLLOW_BODY);
    matchValue("{", FOLLOW_BODY);
    rule_body();
    matchValue("}", FOLLOW_STATEMENT);
  }

  private void rule_for() {
    print("rule_for", 4);
    if (currentValue().equals("for") || currentValue().equals("para")) {
      currentToken++;
    } else {
      error("se esperaba 'for'/'para'", FOLLOW_STATEMENT);
    }
    matchValue("(", FOLLOW_EXPRESSION);
    if (isType(currentValue())) {
      rule_declaration_variable();
    } else {
      rule_assignment();
    }
    matchValue(";", FOLLOW_EXPRESSION);
    rule_expression();
    matchValue(";", FOLLOW_EXPRESSION);
    rule_assignment();
    matchValue(")", FOLLOW_BODY);
    matchValue("{", FOLLOW_BODY);
    rule_body();
    matchValue("}", FOLLOW_STATEMENT);
  }

  private void rule_switch() {
    print("rule_switch", 4);
    matchValue("switch", FOLLOW_STATEMENT);
    matchValue("(", FOLLOW_EXPRESSION);
    rule_expression();
    matchValue(")", FOLLOW_BODY);
    matchValue("{", FOLLOW_BODY);

    while (hasMore() && !currentValue().equals("}")) {
      String val = currentValue();
      if (val.equals("case") || val.equals("caso")) {
        currentToken++;
        rule_expression();
        matchValue(":", FOLLOW_STATEMENT);
      } else if (val.equals("default") || val.equals("predeterminado")) {
        currentToken++;
        matchValue(":", FOLLOW_STATEMENT);
      }

      val = currentValue();
      while (hasMore() &&
             !val.equals("case")   && !val.equals("caso") &&
             !val.equals("default") && !val.equals("predeterminado") &&
             !val.equals("}")) {
        rule_statement();
        val = currentValue();
      }
    }

    matchValue("}", FOLLOW_STATEMENT);
  }

  private void rule_continue() {
    print("rule_continue", 2);
    if (currentValue().equals("continue") || currentValue().equals("continuar")) {
      currentToken++;
    } else {
      error("se esperaba 'continue'/'continuar'", FOLLOW_STATEMENT);
    }
  }

  private void rule_break() {
    print("rule_break", 2);
    if (currentValue().equals("break") || currentValue().equals("romper")) {
      currentToken++;
    } else {
      error("se esperaba 'break'/'romper'", FOLLOW_STATEMENT);
    }
  }

  private void rule_if() {
    print("rule_if", 4);
    if (currentValue().equals("if") || currentValue().equals("si")) {
      currentToken++;
    } else {
      error("se esperaba 'if'/'si'", FOLLOW_STATEMENT);
    }
    matchValue("(", FOLLOW_EXPRESSION);
    rule_expression();
    matchValue(")", FOLLOW_BODY);
    matchValue("{", FOLLOW_BODY);
    rule_body();
    matchValue("}", FOLLOW_STATEMENT);

    if (hasMore() && (currentValue().equals("else") || currentValue().equals("sino"))) {
      currentToken++;
      matchValue("{", FOLLOW_BODY);
      rule_body();
      matchValue("}", FOLLOW_STATEMENT);
    }
  }

  private void rule_expression() {
    print("rule_expression", 5);
    rule_x();
    while (currentValue().equals("|")) {
      currentToken++;
      rule_x();
    }
  }

  private void rule_x() {
    rule_y();
    while (currentValue().equals("&")) {
      currentToken++;
      rule_y();
    }
  }

  private void rule_y() {
    if (currentValue().equals("!")) {
      currentToken++;
    }
    rule_r();
  }

  private void rule_r() {
    rule_e();
    String val = currentValue();
    while (val.equals("!=") || val.equals("==") || val.equals(">") || val.equals("<")) {
      currentToken++;
      if (!inFirstExpression()) {
        error("falta expresión después de '" + val + "'", FOLLOW_EXPRESSION);
        return;
      }
      rule_e();
      val = currentValue();
    }
  }

  private void rule_e() {
    rule_a();
    String val = currentValue();
    while (val.equals("+") || val.equals("-")) {
      currentToken++;
      if (!inFirstExpression()) {
        error("falta expresión después de '" + val + "'", FOLLOW_EXPRESSION);
        return;
      }
      rule_a();
      val = currentValue();
    }
  }

  private void rule_a() {
    rule_b();
    String val = currentValue();
    while (val.equals("*") || val.equals("/")) {
      currentToken++;
      if (!inFirstExpression()) {
        error("falta expresión después de '" + val + "'", FOLLOW_EXPRESSION);
        return;
      }
      rule_b();
      val = currentValue();
    }
  }

  private void rule_b() {
    if (currentValue().equals("-")) {
      currentToken++;
    }
    rule_c();
  }

  private void rule_c() {
    String val  = currentValue();
    String type = currentType();

    if (val.equals("(")) {
      currentToken++;
      rule_expression();
      matchValue(")", FOLLOW_EXPRESSION);

    } else if (type.equals("IDENTIFIER")) {
      if (currentToken + 1 < tokens.size() && tokens.get(currentToken + 1).getValue().equals("(")) {
        rule_call_method();
      } else {
        currentToken++;
      }

    } else if (
        type.equals("INTEGER")     || type.equals("OCTAL")     ||
        type.equals("HEXADECIMAL") || type.equals("BINARY")    ||
        type.equals("FLOAT")       || type.equals("STRING")    ||
        type.equals("CHARACTER")   ||
        val.equals("true")  || val.equals("false") ||
        val.equals("verdadero")    || val.equals("falso")
    ) {
      currentToken++;

    } else {
      error("literal o identificador inválido", FOLLOW_EXPRESSION);
    }
  }
}