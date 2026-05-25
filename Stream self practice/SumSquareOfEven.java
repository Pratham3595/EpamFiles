//Use Stream API to find the sum of the squares of even numbers in the list.
import java.util.Arrays;
import java.util.List;

public class SumSquareOfEven {
    public static void main(String[] args) {
        List<Integer> numbers = Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        // Write your code here
        int res=numbers.stream().filter(n->n%2==0).mapToInt(n->n*n).sum();
        System.out.println(res);
    }
}
