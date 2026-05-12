package lexer;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.util.Set;
import java.util.Vector;

/**
 * Lexer class to analyze the input file
 * This one is an initial version that uses a DFA to recognize binary numbers
 *
 * @author javiergs
 * @version 0.1
 */
public class Lexer {
	private File file;
	private Automata dfa;
	private Vector<Token> tokens;
	private final Set<String> keywords = Set.of("final","if","else","switch","case","default","for","while","do","break","continue","return","void","int","float","double","boolean","char","true","false","null","string", "caso", "print");
	private final Set<String> numericStetes = Set.of("s2", "s3", "s4","s5","s6","s7","s8","s9","s10","s11","s12","s13");

	public static final String LOWERCASE = "abcdefghijklmnopqrstuvwxyz";
    public static final String UPPERCASE = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    public static final String DIGITS = "0123456789";
	
	public Lexer(File file) {
		this.file = file;
		tokens = new Vector<>();
		dfa = new Automata();
		
		// IDENTIFIERS
		dfa.addTransitions("s0", LOWERCASE + UPPERCASE +"_$" ,"s1");
		dfa.addTransitions("s1", LOWERCASE + UPPERCASE + DIGITS + "_$" ,"s1");
		dfa.addAcceptState("s1", "IDENTIFIER");


		// NUMBERS
		dfa.addTransition("s0", '0', "s2");
		dfa.addAcceptState("s2", "INTEGER");
		
		// HEX
		dfa.addTransitions("s2", "xX", "s3");
		dfa.addTransitions("s3", LOWERCASE.substring(0, 6) + UPPERCASE.substring(0, 6) + DIGITS, "s4");
		dfa.addTransitions("s4", LOWERCASE.substring(0, 6) + UPPERCASE.substring(0, 6) + DIGITS, "s4");
		
		dfa.addAcceptState("s4", "HEXADECIMAL");
		
		// BIN
		dfa.addTransitions("s2", "bB", "s5");
		dfa.addTransitions("s5", DIGITS.substring(0,2), "s6");
		dfa.addTransitions("s6", DIGITS.substring(0,2), "s6");
		
		dfa.addAcceptState("s6", "BINARY");
		
		// OCTAL
		dfa.addTransitions("s2", DIGITS.substring(0,8), "s7");
		dfa.addTransitions("s7", DIGITS.substring(0,8), "s7");
		
		dfa.addAcceptState("s7", "OCTAL");

		// INTEGER
		dfa.addTransitions("s0", DIGITS.substring(1), "s8");
		dfa.addTransitions("s8", DIGITS, "s8");

		dfa.addAcceptState("s8", "INTEGER");

		// FLOAT
		dfa.addTransition("s0", '.', "s13");
		dfa.addTransition("s2", '.', "s9");
		dfa.addTransition("s8", '.', "s9");
		dfa.addTransitions("s9", DIGITS, "s10");
		dfa.addTransitions("s10", DIGITS, "s10");
		dfa.addAcceptState("s10", "FLOAT");

        dfa.addTransitions("s2", "eE", "s11");
        dfa.addTransitions("s8", "eE", "s11");
		dfa.addTransitions("s10", "eE", "s11");

		dfa.addTransitions("s11", "+-", "s12");
		dfa.addTransitions("s11", DIGITS, "s13");

		dfa.addTransitions("s12", DIGITS, "s13");
		dfa.addTransitions("s13", DIGITS, "s13");

		dfa.addAcceptState("s13", "FLOAT");
		

		// STRING
		dfa.addTransition("s0", '"', "s14");
		dfa.addTransitions("s14", UPPERCASE + LOWERCASE + DIGITS + "¡!¿?@#$%^&*-_=+(){}[]|';:/.,<>`~ ", "s14");
        dfa.addTransition("s14", '\\', "s19");
		dfa.addTransition("s14", '"', "s15");
		dfa.addAcceptState("s15", "STRING");
		
        dfa.addTransitions("s19", "\"\\'ntbrf", "s14");

		// CHAR
		dfa.addTransition("s0", '\'', "s16");
		dfa.addTransitions("s16", UPPERCASE + LOWERCASE + DIGITS + "¡!¿?@#$%^&*-_=+(){}[]|;:/.,<>\" ", "s17");
        dfa.addTransition("s16", '\\', "s20");
		dfa.addTransition("s17", '\'', "s18");
		
		dfa.addAcceptState("s18", "CHARACTER");

        dfa.addTransitions("s20", "\\'ntbrf", "s17");
	}
	
	public void run() throws IOException {
		try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
			String line;
			int n = 0;
			while ((line = reader.readLine()) != null) {
				algorithm(line, ++n);
			}
		}
	}
	
	private boolean inMultiLineComment = false;
	private void algorithm(String line, int lineNum) {
		String currentState = "s0";
		String nextState;
		String string = "";
		int index = 0;
		boolean inLiteral = false;
		String lastValidState = null;
        char literal = '_';
		
		while (index < line.length()) {
			char currentChar = line.charAt(index);

			if (inMultiLineComment) {
				if (currentChar == '*' && index+1 < line.length() && line.charAt(index+1) == '/'){
					inMultiLineComment = false;
					index++;
				} 

				index++;
				continue;
			}


            if (!inLiteral && (currentChar == '\"' || currentChar == '\'') && currentState != null) {
                inLiteral = true;
                literal = currentChar;

                if (!string.isEmpty() && !"s0".equals(currentState)){
                    String stateName = "ERROR";
                    
                    if (dfa.isAcceptState(currentState)) {
                        stateName = dfa.getAcceptStateName(currentState);
                        stateName = (stateName.equals("IDENTIFIER") && keywords.contains(string)) ? "KEYWORD" : stateName;
                    }

                    tokens.add(new Token(string, stateName, lineNum));

                    currentState = "s0";
                    string = "";
                }
            }

			if (!(isOperator(currentChar, lastValidState) || isDelimiter(currentChar, lastValidState) || isSpace(currentChar)) || inLiteral) {
				nextState = dfa.getNextState(currentState, currentChar);
				string = string + currentChar;
				currentState = nextState;
				lastValidState = currentState != null ? currentState : lastValidState;

                if (inLiteral && currentChar == literal && !("s14".equals(currentState) || "s16".equals(currentState) || "s17".equals(currentState))) {
                    String stateName = null;
                    if (currentState != null && dfa.isAcceptState(currentState)) {
                        stateName = dfa.getAcceptStateName(currentState);
                    }
                    
                    tokens.add(new Token(string, stateName != null ? stateName : "ERROR", lineNum));
                    
                    currentState = "s0";
                    string = "";
                    inLiteral = false;
                    literal = '_';
                }

			} else {
				if (dfa.isAcceptState(currentState)) {
					String stateName = dfa.getAcceptStateName(currentState);
					stateName = (stateName.equals("IDENTIFIER") && keywords.contains(string))? "KEYWORD" : stateName;
					tokens.add(new Token(string, stateName, lineNum));
				} else if (!"s0".equals(currentState)) {
					tokens.add(new Token(string, "ERROR", lineNum));
				}
				if (isOperator(currentChar, lastValidState)) {
					String finalOperator = ""+currentChar;
					if (currentChar == '/' && index+1 < line.length()){ 
						if (line.charAt(index+1) == '/') return;
						else if (line.charAt(index+1) == '*') {
							inMultiLineComment = true;
							return;
						}
					}

					if (index+1 < line.length()){
						if ((currentChar == '+' && line.charAt(index+1)== '+') ||
							(currentChar == '-' && line.charAt(index+1)== '-') ||
                            (currentChar == '&' && line.charAt(index+1)== '&') ||
                            (currentChar == '|' && line.charAt(index+1)== '|') ||
							(line.charAt(index+1)== '=' && (currentChar == '<' || currentChar == '>' || currentChar == '!' || currentChar == '=' || currentChar == '+' || currentChar == '-' || currentChar == '/' || currentChar == '*'))
						) {
							finalOperator += line.charAt(index+1);
							index++;
						}
						
					}

					tokens.add(new Token(finalOperator, "OPERATOR", lineNum));
				} else if (isDelimiter(currentChar, lastValidState)) {
					tokens.add(new Token(currentChar + "", "DELIMITER", lineNum));
				}
				currentState = "s0";
				string = "";
			}
			index++;
		}
		// last word
		if (dfa.isAcceptState(currentState)) {
			String stateName = dfa.getAcceptStateName(currentState);
			stateName = (stateName.equals("IDENTIFIER") && keywords.contains(string)) ? "KEYWORD" : stateName;
			tokens.add(new Token(string, stateName, lineNum));
		} else if (!"s0".equals(currentState)) {
			tokens.add(new Token(string, "ERROR", lineNum));
		}
	}
	
	private boolean isSpace(char c) {
		return c == ' ' || c == '\t' || c == '\n' || c == '\u00A0';
	}
	
	private boolean isDelimiter(char c, String currentState) {
		return c == ',' || c == ';' || c == '(' || c == ')' || c == '{' || c == '}' || c == '[' || c == ']' || c == ':'
		||  (c == '.' && !numericStetes.contains(currentState));
	}
	
	private boolean isOperator(char c, String lastState) {
		return c == '=' || ((c == '+' || c == '-') && !"s11".equals(lastState)) || c == '*' || c == '/' || c == '%' || c == '<' || c == '>' || c == '!' || c == '&' || c == '|' || c == '?';
	}
	
	public void printTokens() {
		for (Token token : tokens) {
			System.out.printf("%10s\t|\t%s\n", token.getValue(), token.getType());
		}
	}
	
	public Vector<Token> getTokens() {
		return tokens;
	}
	
}