//Use Stream API to square each number in the list and collect the result into a new list.
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class Square {
    public static void main(String[] args) {
        List<Integer> numbers = Arrays.asList(1, 2, 3, 4, 5);
        List<Integer>square= numbers.stream().map(n->n*n).collect(Collectors.toList());
        System.out.println(square);
    }
}