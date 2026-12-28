#!/usr/bin/env bash
# S1R-06 L0: blob 级冻结完整性核验（候选树 qa-s1r06-candidate @07b92baa + QA 工作区 @bb5b21e）
# 判据: git show <sha>:<path> | sha256sum 对照冻结清单（CRLF 工作树摘要不可用作判据，S1R-02 教训）
set -u
CAND="D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/qa-s1r06-candidate"
QA="D:/lch/desktop/study/computer/ruance/SConnect-D1-worktrees/qa"
CAND_SHA=07b92baa18c29fc67db37c29ab58b360b51a0655
QA_SHA=bb5b21e
R3SHA=c3c9f9b3a3fe13741bb8c83c144f2f0f41dcfab3
R2SHA=17b237db17d5ab94bb3de197951b87858930f655
S12R2=089d9d80ba4b6795989bffe81e2d7d840486c7ec
S17FIN=7d9ecf6

check() { # tree label, sha, path, expected_digest(sha256:...) or empty
  local label="$1" sha="$2" path="$3" want="$4"
  local got
  got=$(git -C "$label" show "$sha:$path" 2>/dev/null | sha256sum | awk '{print "sha256:"$1}')
  if [ -z "$want" ]; then echo "INFO  [$sha] $path -> $got"; return; fi
  if [ "$got" = "$want" ]; then echo "SAME  [$sha] $path"; else echo "DIFF  [$sha] $path got=$got want=$want"; fi
}

echo "=== A. 候选树 @07b92baa：r3 冻结清单 11 文件 ==="
check "$CAND" "$CAND_SHA" "deliverable/core/src/application/src/test/java/com/sconnect/server/controller/SimulationControllerPiiMaskingTest.java" "sha256:2228f0abbd38b000049df68e299fd02fc00c1ca8f8ba5ef79ed5b48cbb812de6"
check "$CAND" "$CAND_SHA" "deliverable/core/src/application/src/test/java/com/sconnect/server/controller/SimulationControllerRunIdCorrelationTest.java" "sha256:0d82782825b34502042c8633e78bdad039981645fe88a6bcadd52b7bebf357a0"
check "$CAND" "$CAND_SHA" "script/test/simulation-runid-pii-r3.test.mjs" "sha256:6881e5591d2442c78ec4c5f9dce6ff2f54e5c8f4510ffb4f9bd2d3047158284b"
check "$CAND" "$CAND_SHA" "script/test/ui/simulation-pii-r3.e2e.mjs" "sha256:2ae4968a484d37d6e02dec5c504861778216122042d49294aefa4724bae74532"
check "$CAND" "$CAND_SHA" "deliverable/core/src/application/src/test/java/com/sconnect/server/service/simulation/SimulationServiceContractTest.java" "sha256:8f58bfaee9386bedd5ede1b8f8b8be46fc3a7ec0406a3e283c52188045b90d1e"
check "$CAND" "$CAND_SHA" "script/simulation/test_nine_node_reference.py" "sha256:5dd57b2f159d1f5fb99de3ed492ea7781d9a6186ff1e8f66be51522e0d8c891b"
check "$CAND" "$CAND_SHA" "script/test/simulation-nine-node.test.mjs" "sha256:2d614286e1be202099419812577b636407de09f45286cc80e7aeea2bedc17dd5"
check "$CAND" "$CAND_SHA" "script/test/simulation-nine-node-api.test.mjs" "sha256:aa1e7f5d85ddff1a018ec23d11e0671de64dc467f87ff7df8deb1761a16fea15"
check "$CAND" "$CAND_SHA" "script/test/ui/simulation-nine-node.e2e.mjs" "sha256:9981734ff551099b7a220b48d120543379b9fe3c8c1ed443af5719275bf566b5"
check "$CAND" "$CAND_SHA" "deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json" "sha256:a95ab080fff82eeca71ec67005f9497cad9b78f2756b5d4d57bd01fdd6450cb6"
echo "--- run.sh（预期偏差: 候选=S1-007 hunks + r3 注册行 = 9821eec3...; QA r3 分支=e154aee6...）"
check "$CAND" "$CAND_SHA" "script/test/run.sh" ""
check "$CAND" "$CAND_SHA" "script/test/run.sh" "sha256:ceeeffbae1bf7943c521e4b8c207b507c92c6fa6186ead54119c0b385772df8c"

echo "=== B. 候选树：S1-012 r2 测试（089d9d80）与 S1-017 终版测试（7d9ecf6）blob 一致性 ==="
# 注: git -C 需工作树路径（对象库共享于全部 worktree）；sha 作为 show 参数
check "$CAND" "$S12R2" "script/test/deploy/build-gitcommitid.test.sh" ""
check "$CAND" "$S17FIN" "script/test/deploy/edge-schema-install.test.sh" ""
echo "--- 期望（来自修订提交本体）:"
check "$CAND" "$CAND_SHA" "script/test/deploy/build-gitcommitid.test.sh" ""
echo "candidate build-gitcommitid=8fac7fac...; now print 089d9d8/7d9ecf6 versions via shared odb:"
git -C "$CAND" show "$S12R2:script/test/deploy/build-gitcommitid.test.sh" | sha256sum | awk '{print "S12r2 content sha256:", $1}'
git -C "$CAND" show "7d9ecf6:script/test/deploy/edge-schema-install.test.sh" | sha256sum | awk '{print "S17final content sha256:", $1}'
git -C "$CAND" rev-parse "$CAND_SHA:script/test/deploy/build-gitcommitid.test.sh" "$S12R2:script/test/deploy/build-gitcommitid.test.sh"
git -C "$CAND" rev-parse "$CAND_SHA:script/test/deploy/edge-schema-install.test.sh" "7d9ecf6:script/test/deploy/edge-schema-install.test.sh"

echo "=== C. QA 工作区 @bb5b21e：r3 分支测试资产与冻结点 c3c9f9b 逐位一致 ==="
check "$QA" "$R3SHA" "script/test/simulation-runid-pii-r3.test.mjs" ""
check "$QA" "$QA_SHA" "script/test/simulation-runid-pii-r3.test.mjs" ""
check "$QA" "$QA_SHA" "script/test/ui/simulation-pii-r3.e2e.mjs" ""
check "$QA" "$QA_SHA" "script/test/run.sh" ""

echo "=== D. r2 冻结点 17b237db 的 54 项承载文件在候选树的 blob 一致性（=A 的 6 文件，防混用双记） ==="
for f in "deliverable/core/src/application/src/test/java/com/sconnect/server/service/simulation/SimulationServiceContractTest.java" "script/simulation/test_nine_node_reference.py" "script/test/simulation-nine-node.test.mjs" "script/test/simulation-nine-node-api.test.mjs" "script/test/ui/simulation-nine-node.e2e.mjs" "deliverable/core/src/application/src/main/resources/simulation/ieee9_wscc.json"; do
  a=$(git -C "$CAND" show "$R2SHA:$f" | sha256sum | awk '{print $1}')
  b=$(git -C "$CAND" show "$CAND_SHA:$f" | sha256sum | awk '{print $1}')
  if [ "$a" = "$b" ]; then echo "SAME  [r2->candidate] $f ($a)"; else echo "DIFF  [r2->candidate] $f r2=$a cand=$b"; fi
done
