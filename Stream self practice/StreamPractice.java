import java.lang.Character;
import java.util.*;
import java.util.stream.Collectors;

public class StreamPractice {

    public StreamPractice() {
        List<Integer> numbers = Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        // Filter even numbers and print them
        // Expected: 2, 4, 6, 8, 10
        numbers.stream()
            .filter(n->n%2==0)
            .forEach(System.out::println);

        List<String> words = Arrays.asList("java", "stream", "api");
        // Convert all to uppercase and collect to list
        // Expected: [JAVA, STREAM, API]
        System.out.println(words.stream()
            .map(s->s.toUpperCase())
            .collect(Collectors.toList()));

        List<String> fruits = Arrays.asList("apple", "banana", "apple", "orange");
        // Count total elements
        // Expected: 4
        System.out.println(fruits.stream().count());

        List<Integer> nums = Arrays.asList(10, 20, 30, 40, 50);
        // Find first number greater than 15
        // Expected: Optional[20]
        System.out.println(nums.stream().filter(n->n>15).findFirst());

        List<Integer> numbers1 = Arrays.asList(1, 2, 2, 3, 3, 3, 4, 4, 4, 4);
        // Get distinct numbers
        // Expected: [1, 2, 3, 4]
        numbers1.stream()
            .distinct()
            .collect(Collectors.toList()).forEach(System.out::print);
        System.out.println();

        List<Integer> nums1 = Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        // Get first 5 elements
        // Expected: [1, 2, 3, 4, 5]
        nums1.stream().limit(5).forEach(System.out::print);
        System.out.println();

        List<Integer> nums2 = Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        // Skip first 3 and get remaining
        // Expected: [4, 5, 6, 7, 8, 9, 10]
        nums2.stream().skip(3).forEach(System.out::print);
        System.out.println();

        List<Integer> nums3 = Arrays.asList(5, 2, 8, 1, 9, 3);
        // Sort in ascending order
        // Expected: [1, 2, 3, 5, 8, 9]
        nums3.stream().sorted().forEach(System.out::print);
        System.out.println();

        List<List<Integer>> list = Arrays.asList(
        Arrays.asList(1, 2, 3),
        Arrays.asList(4, 5, 6),
        Arrays.asList(7, 8, 9)
        );
        // Flatten and collect to single list
        // Expected: [1, 2, 3, 4, 5, 6, 7, 8, 9]
        System.out.println(list.stream().flatMap(List::stream).collect(Collectors.toList()));

        List<Integer> numbers2 = Arrays.asList(1, 2, 3, 4, 5);
        // Calculate sum using reduce
        // Expected: 15
        System.out.println(numbers2.stream().reduce(0,(a,b)->a+b));

    List<String> words1 = Arrays.asList("apple", "apricot", "banana", "blueberry", "cherry");
    TreeMap<Character, List<String>> treeMap = words1.stream()
        .collect(Collectors.groupingBy(
            s -> s.charAt(0),
            TreeMap::new,
            Collectors.toList()
        ));
    System.out.println(treeMap);

        List<Integer> numbers3 = Arrays.asList(22,20,21,1,2,3,30,31,40,44);
        TreeMap<Integer, List<Integer>> treeMap1 = numbers3.stream()
                .collect(Collectors.groupingBy(
                        n -> (n / 10) * 10,
                        TreeMap::new,
                        Collectors.toList()
                ));
        System.out.println(treeMap1);
   }

    public static void main(String[] args) {
        StreamPractice ob=new StreamPractice();
    }
    
}
