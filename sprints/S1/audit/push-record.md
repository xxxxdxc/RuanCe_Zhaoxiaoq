# 推送记录（2026-12-28，组长授权后执行）

- 授权：组长 2026-12-28 归档推送指令（11 分支，排除 prep/devops-liaochenhao；演示密码脱敏）
- 身份：GCM 已存 GitHub 账号 YunMu63（本机唯一已授权身份，未借用他人身份；凭据未回显）
- 方式：单条 git push 多 refspec（原子事务）；无 force/push --all/删分支；main 未触碰
- 推送后 ls-remote 回读：11/11 远端 SHA 与本地逐位一致（核对时间 2026-12-28）

| 分支 | 远端 SHA（已核对） |
|---|---|
| feat/s1-007-deploy-chain-fixes | 2c9b40a0025f9662583e9ac4f67739b3d2dc6261 |
| feat/s1-008-pbi001-pbi004-nine-node | f903e4a1e33f2bad13575c39d369a48ff892f210 |
| feat/s1-013-worktree-build-fixes | 4397cc8ba8c406843349e978c7a1a0c695944235 |
| feat/s1-017-edge-schema-install | c4001e270ea9b0dbfb44c869d23d21af696eb89a |
| test/s1-005-nine-node-metadata | 6eb79275036bf142bc8ca752f5af0813d5e4bbc6 |
| test/s1-005-nine-node-metadata-r2 | b3062184c16895b6afc99e9fd84cd2518b5bfd72 |
| test/s1-012-build-gitcommitid | 80923bc90539f99d5f0662a9acb1b7d785b7642b |
| test/s1-012-build-gitcommitid-r2 | 46c3050c3aeaeefc66a946b2e24007c5963f7fbb |
| integration/d1-devops | 6a36b5af7c4e0b00a57dd01deec2d6700c25007a |
| integration/d1-architect | 6c255bfdef0c70ce1d0d613f200bda0807d336d2 |
| archive/s1-before-remediation | d17ed7cba8528c671f439a6bc2c9930e0acff50a |

拉取入口：https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq（另一台电脑：git fetch origin 后按上表核对）
归档入口：https://github.com/xxxxdxc/RuanCe_Zhaoxiaoq/tree/archive/s1-before-remediation（审计材料见 sprints/S1/audit/）
