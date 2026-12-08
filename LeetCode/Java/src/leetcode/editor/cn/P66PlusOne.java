package leetcode.editor.cn;

import java.util.*;

public class P66PlusOne {

    public static void main(String[] args) {
        // TODO: 本地测试
    }

    //leetcode submit region begin(Prohibit modification and deletion)
    class Solution {
        public int[] plusOne(int[] digits) {
            for (int i = digits.length - 1; i >= 0; i--) {
                // 判断当前位是不是9
                if (digits[i] == 9) {
                    // 进位
                    digits[i] = 0;
                } else {
                    // 加1并返回,因为加1后，不涉及进位
                    digits[i] += 1;
                    return digits;
                }
            }
            // 走到这里，说明前面的都是9
            int[] res = new int[digits.length + 1];
            res[0] = 1;
            return res;
        }
    }
//leetcode submit region end(Prohibit modification and deletion)

}