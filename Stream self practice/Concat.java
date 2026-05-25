//Use Stream API to find the concatenation of the first two words that have even lengths.
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class Concat {
    public static void main(String[] args) {
        List<String> words = Arrays.asList("apple", "banana", "cherry", "date", "elderberry");
        // Write your code here
        System.out.println(words.stream().filter(n->n.length()%2==0).limit(2).collect(Collectors.joining()));
    }
}
