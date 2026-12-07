package leetcode.editor.cn;

import java.util.*;

public class P121BestTimeToBuyAndSellStock {

    public static void main(String[] args) {
        // TODO: 本地测试
    }

    //leetcode submit region begin(Prohibit modification and deletion)
    class Solution {
        public int maxProfit(int[] prices) {
            int min = prices[0];
            int max = 0;

            for (int p : prices) {
                if (p < min){
                    min = p;
                }else{
                    max = Math.max(max, p - min);;
                }
            }

            return max;
        }
    }
//leetcode submit region end(Prohibit modification and deletion)

}