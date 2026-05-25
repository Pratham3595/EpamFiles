//Use Stream API to count the total number of distinct words (case-insensitive) in all the sentences.

import java.util.Arrays;
import java.util.List;

public class Count {
    public static void main(String[] args) {
        List<String> sentences = Arrays.asList(
                "Java Stream API provides a fluent interface for processing sequences of elements.",
                "It supports functional-style operations on streams of elements, such as map-reduce transformations.",
                "In this exercise, you need to count the total number of words in all sentences."
        );
        // Write your code here
        Long i=sentences.stream().flatMap(s->Arrays.stream(s.split(" "))).distinct().count();
        System.out.println(i);
    }
}