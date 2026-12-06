package br.com.nexus.browser;
import java.util.HashSet;
import java.util.Arrays;
public final class PolicyTest {
    static void check(boolean b) { if (!b) throw new AssertionError("Policy test failed"); }
    public static void main(String[] args) {
        HashSet<String> domains = new HashSet<>(Arrays.asList("doubleclick.net", "adservice.google.com"));
        check(UrlPolicy.blocked("ADS.DoubleClick.Net.", domains));
        check(!UrlPolicy.blocked("notdoubleclick.net", domains));
        check(!UrlPolicy.blocked("doubleclick.net.example.org", domains));
        check(!UrlPolicy.blocked("www.google.com.br", domains));
        check(UrlPolicy.address("café com leite").equals("https://www.google.com.br/search?q=caf%C3%A9+com+leite"));
        check(UrlPolicy.address("example.org").equals("https://example.org"));
        check(UrlPolicy.address("http://example.org").equals("https://example.org"));
        check(UrlPolicy.address("file:///data/local/tmp") == null);
        check(UrlPolicy.address("javascript:alert(1)") == null);
        check(!UrlPolicy.https("https://google.com@evil.org"));
        check(UrlPolicy.https("https://www.google.com.br/search?q=nexus"));
        System.out.println("11 testes de política aprovados.");
    }
}
