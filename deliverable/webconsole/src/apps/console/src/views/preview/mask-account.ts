/**
 * AC04 通用脱敏（S1R-03，AUD-09 页面面）：仿真预览区的「当前登录状态」不渲染账号
 * 邮箱原文。S1R-02 r3 冻结 E2E 对 #simulation-preview 的渲染文本断言不含登录账号
 * 邮箱（应用外壳右上角账号菜单属展示层观察项，不在此口径内）。
 *
 * 策略与后端日志的 userRef 同源互补：
 *  - 演示账号按白名单映射为中性展示名（smoke.sh 同源公开值）；
 *  - 其余账号渲染「本地部分前两位 + *** + 域名」——保留可辨认性，原文不出现。
 */

/** 演示账号 → 展示名（仓库公开演示值，非真实账号）。 */
const DEMO_ACCOUNT_LABELS: Record<string, string> = {
  'customer@sconnect.org': '演示客户账号',
  'tenant@sconnect.org': '演示租户账号',
};

/** 输入含 @（视为邮箱形态）时，返回值不得包含输入原文。 */
export function maskAccountName(username: string): string {
  if (!username) return '';
  const labeled = DEMO_ACCOUNT_LABELS[username];
  if (labeled) return labeled;
  const at = username.indexOf('@');
  if (at <= 0) return `${username.slice(0, 2)}***`;
  return `${username.slice(0, Math.min(2, at))}***${username.slice(at)}`;
}
