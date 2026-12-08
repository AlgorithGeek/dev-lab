package leetcode.editor.cn;

import java.util.*;

public class P283MoveZeroes {

    public static void main(String[] args) {
        // TODO: 本地测试
    }

    //leetcode submit region begin(Prohibit modification and deletion)
    class Solution {
        public void moveZeroes(int[] nums) {
            if (nums.length <= 1) {
                return;
            }
            // 指向 0
            int left = 0;
            // 指向 0 后的第一个非0
            int right = left + 1;

            while (true) {
                // 如果一路过去没有0了，或者一路过去0后面也没有非0了，就退出
                if (left >= nums.length || right >= nums.length) {
                    return;
                }
                if (nums[left] != 0) {
                    left++;
                    right = left + 1;
                    continue;
                }
                if (nums[right] == 0) {
                    right++;
                    continue;
                }
                swap(nums, left, right);
                ++left;
                ++right;
            }

        }

        private void swap(int[] nums, int i, int j) {
            int temp = nums[i];
            nums[i] = nums[j];
            nums[j] = temp;
        }
    }
//leetcode submit region end(Prohibit modification and deletion)

}