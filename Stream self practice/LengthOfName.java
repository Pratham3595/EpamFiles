//Use Stream API to find the length of the longest name in the list.
 import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class LengthOfName {
        public static void main(String[] args) {
            List<String> names = Arrays.asList("Alice", "Bob", "Charlie", "David", "Eva");
            // Write your code here
            Integer len=names.stream().map(n->n.length()).sorted().collect(Collectors.toList()).reversed().getFirst();
            System.out.println(len);
        }
}
