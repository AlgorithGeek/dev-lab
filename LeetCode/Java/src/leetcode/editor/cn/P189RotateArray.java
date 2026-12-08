package leetcode.editor.cn;

import java.util.*;

public class P189RotateArray {

    public static void main(String[] args) {
        // TODO: 本地测试
    }

    //leetcode submit region begin(Prohibit modification and deletion)
    class Solution {
        public void rotate(int[] nums, int k) {
            // 元素个数
            int n = nums.length;

            k %= n;

            // 三次反转
            reverse(nums, 0, nums.length - 1);
            reverse(nums, 0, k - 1);
            reverse(nums, k, nums.length - 1);
        }

        private void reverse(int[] nums, int left, int right) {
            while (left < right) {
                int temp = nums[left];
                nums[left] = nums[right];
                nums[right] = temp;

                left++;
                right--;
            }
        }
    }
    //leetcode submit region end(Prohibit modification and deletion)

}