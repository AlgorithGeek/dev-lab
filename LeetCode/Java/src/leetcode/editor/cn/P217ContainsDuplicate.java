package leetcode.editor.cn;

import java.util.*;

public class P217ContainsDuplicate {

    public static void main(String[] args) {
        // TODO: 本地测试
    }

    //leetcode submit region begin(Prohibit modification and deletion)
class Solution {
    public boolean containsDuplicate(int[] nums) {
        Set<Integer> s = new HashSet<>();
        for (int num : nums) {
            if (!s.add(num)) {
                return true;
            }
        }
        return false;
    }
}
//leetcode submit region end(Prohibit modification and deletion)

}