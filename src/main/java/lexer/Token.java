/**
 * A Token is a pair of a value (string or word) and its type
 *
 * @author javiergs
 * @version 1.0
 */
package lexer;

public class Token {
	
	private String value;
	private String type;
	private int line;
	
	public Token(String value, String type, int line) {
		this.value = value;
		this.type = type;
		this.line = line;
	}
	
	public String getValue() {
		return value;
	}
	
	public String getType() {
		return type;
	}

	public int getLine() {
		return line;
	}
}