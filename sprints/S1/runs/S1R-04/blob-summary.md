# S1R-04 关键文件 blob 摘要（integration/s1-final @07b92baa18c29fc67db37c29ab58b360b51a0655，tree 9bc4a29ebf9c166ac63dcd2d49e04716264dfa53）
# 生成命令：git ls-tree -r HEAD -- <paths> 及 git cat-file blob HEAD:<path> | sha256sum

## 1. git ls-tree（关键路径）
```
100644 blob 9ccff1eb2d1de81201515fcb09043cb5af95fde7	deliverable/connectivity/script/build.ps1
100755 blob a0a256044e7627142f035402ca475767fd1df1d0	deliverable/connectivity/script/build.sh
100644 blob 10cb6c275859ddab231e87e1ba4f639efdc2da9b	deliverable/connectivity/script/package.ps1
100755 blob f9f4fa72ace983f34ba204cfcbe81d7ef7292b6d	deliverable/connectivity/script/package.sh
100644 blob 0e9c6811f9310ec2583a9640dce9606f092a4887	deliverable/connectivity/script/run.ps1
100755 blob 5009af3d5901543eec655e32f183d3ecc4a1776b	deliverable/connectivity/script/run.sh
100644 blob 9ccff1eb2d1de81201515fcb09043cb5af95fde7	deliverable/core/script/build.ps1
100755 blob c8de719931ed5ae72bbc25a16d5712871b5f8159	deliverable/core/script/build.sh
100644 blob 10cb6c275859ddab231e87e1ba4f639efdc2da9b	deliverable/core/script/package.ps1
100755 blob f9f4fa72ace983f34ba204cfcbe81d7ef7292b6d	deliverable/core/script/package.sh
100644 blob 0e9c6811f9310ec2583a9640dce9606f092a4887	deliverable/core/script/run.ps1
100755 blob 5009af3d5901543eec655e32f183d3ecc4a1776b	deliverable/core/script/run.sh
100644 blob 9ccff1eb2d1de81201515fcb09043cb5af95fde7	deliverable/edgeruntime/script/build.ps1
100755 blob c8de719931ed5ae72bbc25a16d5712871b5f8159	deliverable/edgeruntime/script/build.sh
100644 blob 10cb6c275859ddab231e87e1ba4f639efdc2da9b	deliverable/edgeruntime/script/package.ps1
100755 blob f9f4fa72ace983f34ba204cfcbe81d7ef7292b6d	deliverable/edgeruntime/script/package.sh
100644 blob 0e9c6811f9310ec2583a9640dce9606f092a4887	deliverable/edgeruntime/script/run.ps1
100755 blob 5009af3d5901543eec655e32f183d3ecc4a1776b	deliverable/edgeruntime/script/run.sh
100644 blob c3f3c2b7861695463ac126eb3a03da08d0976b9e	deliverable/webconsole/script/build.ps1
100755 blob bd86c372a147b58cb4c34977f17a9fb423eb854b	deliverable/webconsole/script/build.sh
100644 blob 10cb6c275859ddab231e87e1ba4f639efdc2da9b	deliverable/webconsole/script/package.ps1
100755 blob f9f4fa72ace983f34ba204cfcbe81d7ef7292b6d	deliverable/webconsole/script/package.sh
100644 blob a0a93f7712e2168e4cf8147b5233d10da43509af	deliverable/webconsole/script/run.ps1
100755 blob 600a2109a7066fc63f688642d08377b1763ca6dc	deliverable/webconsole/script/run.sh
100644 blob 6f91b0171f04e1b971a85092cdc7bae519625380	script/_deploy-common.ps1
100644 blob 8d2ff7353fda9ceb70867255a930f4ca8fcbc663	script/_deploy-common.sh
100644 blob d1c60fb2e36a75ac21d506342c67b9dc707618ae	script/build-source.ps1
100644 blob eba61573a328d92803be86f026a6a4d726d62463	script/build-source.sh
100644 blob 30febdf70c6002601eeb58806cd7b0779e6fb1ec	script/build.ps1
100755 blob af039be33ac236d419791fc7be2d890618d303dd	script/build.sh
100644 blob 78692760a9a312117d994dd4cecf11a579d05063	script/check/architecture.py
100755 blob 95f14a032300eaea2cc06eead429cfb298a09dc9	script/check/architecture.sh
100644 blob 7e73348902d50d8d65494c96ca4fc66ba228703c	script/check/d1_regression_test.py
100644 blob 2f7bb9fe289653f422618ef7b01dddd3ff8795a6	script/check/endpoints-allowlist.txt
100644 blob c2df15cb701e5b01d8b4d42c63454b026649c529	script/check/endpoints.py
100755 blob 04856aaf2e5fc0d2cf9c460ab439050f2f855e5e	script/check/endpoints.sh
100644 blob bbd8e2f6e650f6d7bd9ea32acce01da989c508b6	script/check/fixtures/architecture/arch01/fail/deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/LoadScenarioService.java
100644 blob eec36cf70114014e2f4d1c3b77f4ed6d6575c081	script/check/fixtures/architecture/arch01/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java
100644 blob 337c5dc04f03fdc15392b8ac59456b0d3e66ae45	script/check/fixtures/architecture/arch01/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java
100644 blob 70c16e864d715300bd304959b69703d54698d6bd	script/check/fixtures/architecture/arch02/fail/deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java
100644 blob c851d01490950e747dbab54c106719e73cb1d8f4	script/check/fixtures/architecture/arch02/fail/deliverable/core/src/application/src/main/java/com/sconnect/server/service/scenario/ScenarioRunner.java
100644 blob 49a4c9e6cf0f593b3771530043d02bee8500bfbc	script/check/fixtures/architecture/arch02/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java
100644 blob d5fa5c1ca3fbea7828be75c3b2a43c8b3ff4e154	script/check/fixtures/architecture/arch02/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java
100644 blob a77151ffcbbc9fd4f4479bc247cbc99047816670	script/check/fixtures/architecture/arch02/pass/deliverable/core/src/application/src/test/java/com/sconnect/server/service/simulation/SimulationServiceReapTest.java
100644 blob 69ff47b9d6a8187bd1032f84548ea32c5bf8aa69	script/check/fixtures/architecture/arch03/fail/added-imports.patch
100644 blob 1aaf7b812e31d46db97b26e5ef5a6b910c446503	script/check/fixtures/architecture/arch03/fail/deliverable/core/src/application/src/main/java/com/sconnect/server/service/scenario/ScenarioService.java
100644 blob 2175f0c5cdd97a3a3c41b74fcd684499d163776f	script/check/fixtures/architecture/arch03/fail/deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java
100644 blob 38e6cd84d1ca17e58abddb34dd5e31aa86c9a0b8	script/check/fixtures/architecture/arch03/pass/added-imports.patch
100644 blob dfeb33b5d377c2259b8a9762d50825393a8c7603	script/check/fixtures/architecture/arch03/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/common/Contract.java
100644 blob 1326e392baca5d5897b69b20318e5d3c11c3e92d	script/check/fixtures/architecture/arch03/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/service/legacy/a/LegacyA.java
100644 blob 8a21a4df37f0ef22144a758b2eba9f863de1e417	script/check/fixtures/architecture/arch03/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/service/legacy/b/LegacyB.java
100644 blob 4dbd0ebb17eb9ab2f75ae20f211d6e7b484f5de6	script/check/fixtures/architecture/arch03/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/service/scenario/ScenarioService.java
100644 blob c5c70e9e4b2c9e9460ab0620b7f4429e62b02728	script/check/fixtures/architecture/arch03/pass/deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java
100644 blob 6e727678d3aad19cbf83d7009612d6012e90410f	script/check/fixtures/freeze/frozen/frozen_test.txt
100644 blob 3d497a07a6e58fe52141c87d65da9c86584595b7	script/check/fixtures/freeze/manifest.malformed.json
100644 blob bcb509f301a324b07e41a0e2d9c856caf2161647	script/check/fixtures/freeze/manifest.template.json
100644 blob 7c1eef71eb93319083caa6e578131f9e20518b64	script/check/fixtures/freeze/results.malformed.json
100644 blob 649c48090633693afe48706f40d46f87172d4a00	script/check/fixtures/freeze/results.missing.json
100644 blob 9207b834d549044304ea255f76477c2c16514eab	script/check/fixtures/freeze/results.skipped.json
100644 blob 3668eb8a78777ce6b446c1ec1f6cd25c10a08bda	script/check/fixtures/freeze/results.valid.json
100644 blob f16d32da286594f70309951fecf2112da0f24cdd	script/check/fixtures/scope/allow-pass.json
100644 blob 244f3e1a7467c5318dd0900ebd4b4050239da21a	script/check/fixtures/scope/invalid-base.json
100644 blob 3ca11f11225d7eaf4be93ca4ae251df571ead490	script/check/fixtures/scope/missing-allow.json
100644 blob f8ef63b4d63c3393d901050321423cc7deaca694	script/check/fixtures/scope/missing-base.json
100644 blob 251782bc743dd8831d335ca6f75a1c4cb5f4b14b	script/check/fixtures/scope/out-of-scope.json
100644 blob 9ffb202ce4953506e19aee3bee04d4e2ac5d09f2	script/check/fixtures/scope/protected-path.json
100644 blob bf7bf67f55c2c31fa07b7a3927d87489ea75b473	script/check/freeze.py
100755 blob 0e77133bc7228a6702639af864a53b589157c20f	script/check/freeze.sh
100755 blob a1f9f4a720c11635832b8f9761dfa170d9072a01	script/check/naming.sh
100755 blob 67bc539294f001ab42a00669c4315c9ce37f8bf0	script/check/openapi.sh
100644 blob dec4326bcf84aa6d77ef73b4d1c5fa836855f3f3	script/check/scope.py
100755 blob 890933d84b4fbf6283dd038bc8fce05682a28cc1	script/check/scope.sh
100755 blob 9fc42634f6d1c3afa0c75d2289fb6125227f523a	script/check/scripts.sh
100755 blob d5357405a8994525ba9a6c0d1753badb89f43b4b	script/check/service-types.sh
100755 blob 8615211b8fbaf29fcf3db5f7d25f6b2b0843c12c	script/check/upstream-diff.sh
100644 blob 3f656f1e5ab9de79abdc73479246983bc8e3964c	script/check/widgets.py
100755 blob 486ea7be7053d36d20064abbba964b933b077d7c	script/check/widgets.sh
100644 blob f0452674b805bd162678ba0b2417feb06bce36ec	script/database/inventory.sql
100755 blob a38c25977a12da5822a6da4161b561bb1a09775d	script/database/migrate.sh
100644 blob cd5687d68c05906495b80dfadfca8e46d39aeec9	script/database/readme.md
100644 blob 06a10cc19f8116b2a6fe1daf1289d7d30f217399	script/deploy/app.yml
100644 blob 49937e7140a70d3fc666e720524f9a5e870e3fad	script/deploy/compose.yml
100644 blob 0649e100834717c9fb7b5f08edf4ef5e28b5e735	script/deploy/deploy.env
100644 blob fb0eaa7319d1013c51117fdb65d98d1f7a4ac1e4	script/deploy/down.ps1
100755 blob 7ec4b4b2d7ea6081e46e30f4126ce2d7d21707c7	script/deploy/down.sh
100644 blob 6bbdef9f3772249a7e14fabe171c5544b4b8cf0c	script/deploy/downlink_check.py
100644 blob c3f1850d341c642a437e992b5b037f21576ec981	script/deploy/env/core.env
100644 blob 92167e224eede3782fdf75fc0ed19072d14154be	script/deploy/env/edge.env
100644 blob 9eeecdfc7dfe092a70a296ad3bbbef278468517a	script/deploy/env/integration-executor.env
100644 blob 00b66e614299535b16f2bad118c1162455a1d054	script/deploy/env/report.env
100644 blob d9a84a1aff865306abb3a336f2e97c760e93a2e4	script/deploy/env/transport-coap.env
100644 blob ff9d781c2d30e62b65869798463d29fdd1165ce7	script/deploy/env/transport-http.env
100644 blob 1ab4ad6e79a164082974be9280279fb19943e69e	script/deploy/env/transport-lwm2m.env
100644 blob 7c9ace4045df8a34aad5c09b91fa06a9230572e5	script/deploy/env/transport-mqtt-1.env
100644 blob 9807e8ee51c0d27a7df5e405a205dc5f12fd28bb	script/deploy/env/transport-mqtt-2.env
100644 blob 3b6a17cbbd3f3cdd380107ac012adb04b57cd3ad	script/deploy/env/transport-snmp.env
100644 blob 77c270f4d8478d9915a41bad49d60decf5d0f9bb	script/deploy/image/app.Dockerfile
100644 blob 5edf36f7838fd3f9f57e8c22e59abd647311289c	script/deploy/image/webconsole.Dockerfile
100644 blob e47c94a254f97b760ed4ba9f7371fc056ead6941	script/deploy/image/webconsole.conf.template
100644 blob 1d09840f47534c68931b702fdda9ef8f820868e9	script/deploy/infra.yml
100644 blob 2ce0e6093fe004b941dcdb0a281c7014b934e41c	script/deploy/init/cassandra-keyspace.cql
100644 blob 27bce76f4152844ddbec278b679e1994c59778f7	script/deploy/init/postgres-events.sql
100644 blob 6d4252c06381155826b1ae70e78f3d96f29cfbd6	script/deploy/install-edge.sh
100755 blob d7433838181fd38931c39488d2d8135341e1bf71	script/deploy/install.sh
100644 blob b188e35938a16f7bb7c08a76e1bdb740ab405596	script/deploy/kubernetes/readme.md
100755 blob dd3000a53ce1158358c14609ec5d667ac8a43952	script/deploy/mqtt_publish.py
100644 blob 7b053391cd2d2cb6ffd36f6fe55725da7b03eb1d	script/deploy/run.ps1
100755 blob fb062799ad3a20dce065969fda7213a5ebf3db03	script/deploy/run.sh
100644 blob 9dec3daa265cbf65626aa63faea9178b0dbf8caa	script/deploy/scenarios.py
100644 blob b88ab4f96153b32933729f57f39f0c11b3f4a9a3	script/deploy/smoke.ps1
100755 blob fa63210bf6cf5e9da36706950c6913ad2716de33	script/deploy/smoke.sh
100644 blob e48e332b9b09ac5be8af14ac61bdc7e2d48be01d	script/deploy/up.ps1
100755 blob 5e7cf66e212e126e134ae5af92c4b6614ad14956	script/deploy/up.sh
100644 blob 4f42636f30db7dd1b0d783e30cca36d6dffe92cb	script/gen/openapi-client.py
100755 blob 0400643370b765971502d8a241b0ee513f8f82db	script/gen/openapi-client.sh
100644 blob 01172f0fa0cb001c275cad7e39bc22d38951053e	script/governance/README.md
100644 blob e558b4063cb5329c4c703589e116ffa7ee0f8d03	script/governance/check.ps1
100644 blob 49e12f34ea50cd6293f67cde04f7009a53c804ac	script/package.ps1
100755 blob a55471360dedc3a1e653e1a6d38d4cb7d8048aee	script/package.sh
100644 blob b23cda71a25185377ccd3fb81945cea155ce54c8	script/release-package.ps1
100644 blob f7b5b449bef6b688e830321797aa4e0bc2d975ed	script/release-package.sh
100644 blob d371a6a6589f2dd2407a9667b3651ebbad6c0e13	script/release_zip.py
100644 blob bc2a20ecf31aad5172dec3c38e10f0f6c8c8229e	script/simulation/README.md
100644 blob 4ec7d5927d3614d70727a23f3734f4df54e55e8e	script/simulation/requirements.txt
100644 blob 0da81087326124f667ed48a1fc3b73a55a1d0de3	script/simulation/simulate.py
100644 blob b079691f83d1b9d3c270417f934e06a8f6a42120	script/simulation/simulate_worker.py
100644 blob 10f12942b2b4af8aa3503c513c4e6d51655470a5	script/simulation/test_nine_node_reference.py
100644 blob 426ce64ef7fa9516b83c96b531cc50598633426c	script/simulation/test_simulate.py
100644 blob c3f3c2b7861695463ac126eb3a03da08d0976b9e	script/templates/build.ps1
100755 blob 29a569a481ee7dc30c6b1d5698b3432a8a437845	script/templates/build.sh
100644 blob 10cb6c275859ddab231e87e1ba4f639efdc2da9b	script/templates/package.ps1
100755 blob f9f4fa72ace983f34ba204cfcbe81d7ef7292b6d	script/templates/package.sh
100644 blob a0a93f7712e2168e4cf8147b5233d10da43509af	script/templates/run.ps1
100755 blob 600a2109a7066fc63f688642d08377b1763ca6dc	script/templates/run.sh
100644 blob 76641a02d4c93779814c826c6a5ef07a5e969805	script/templates/test.ps1
100755 blob 1737f495f6257a147215226fbf79f5deb5f37916	script/templates/test.sh
100644 blob 37f2a31413442a60412664029613a0c22d76f4d7	script/test.ps1
100755 blob 919fff72d89ffebb2da8d06aa795d16a05dee912	script/test.sh
100644 blob 22639a0ac0d0f2769d859a5c3dbd864cf9f61391	script/test/README.md
100644 blob 110c38168f91a7034a87f5e70accbe637aa8b2e9	script/test/deploy/.gitattributes
100644 blob d36d429c98aed7fbc9d0a91f98b02661b298e7a0	script/test/deploy/build-gitcommitid.test.sh
100644 blob 966da25aa8ac3c50dc4dfee0539313828de1539c	script/test/deploy/edge-schema-install.test.sh
100644 blob 4ef75103422b54426635419a963cd90e493c555d	script/test/deploy/generate-env.test.sh
100644 blob 6c6c9c4843d7352dd142761b1ce7f458ac90ec66	script/test/deploy/install-ports.test.sh
100644 blob ed9692c7f22cd6aeb5bf1acddc9cd47c4cd8b48c	script/test/deploy/lib.sh
100644 blob 7b19a344e7f6a49b1431591754fc446815af1416	script/test/deploy/lockfile_integrity_check.py
100644 blob c6ebff5453e2d6237d5fe12803ec239c49f5912b	script/test/deploy/run-gitcommitid.test.sh
100644 blob 6311dcc35dafd8795a81006a0ec29e5e0e3afab4	script/test/deploy/xcontainers-build.test.sh
100644 blob fd697edfef19a4b373cff19cac2b8fb6fc34c82c	script/test/generated-exceptions.txt
100644 blob e321e64d6bd242ebc2755f721a21666d73846eca	script/test/parity-baseline.json
100644 blob e33ed3efb2db870480db224e953c59c0fa493c82	script/test/parity-gaps.txt
100644 blob 090f1fd7da1347785786403c64daafaf151fc0e2	script/test/parity-renames.txt
100755 blob 9821eec3700c1410c7ce1d628a2d80837daa0e22	script/test/run.sh
100644 blob 6ac1fcaa88c46130dd4b6627178b0010cb61cd8a	script/test/simulation-mask-account.test.mjs
100644 blob bdf23f6601ff9e22543b340a549ee15b9539f145	script/test/simulation-nine-node-api.test.mjs
100644 blob 0786d8f2fecab9ecad3ecf9b599c7c149391e328	script/test/simulation-nine-node.test.mjs
100644 blob 8b30b35498771b53b6e46939baccbeb1d97ba806	script/test/simulation-runid-pii-r3.test.mjs
100644 blob 36faca3823d11a704b086d535d75d8eaf703ac8a	script/test/simulation-ui.test.mjs
100644 blob e03aedd0c2569e148c42bac0eadba47ff76d6279	script/test/test_api_contract.py
100644 blob 5d0801838c7196bb57a4e338c306bda5d354827b	script/test/test_parity.py
100644 blob 863e5118f15a5d9690f1f486b7e676aa5078beb6	script/test/test_ui_contract.py
100644 blob 341880be106eaa1322c9d26f537d2fbf86080461	script/test/ui/reports.spec.mjs
100644 blob 32f04c9aa17874b19cf7bae417364971bb523298	script/test/ui/simulation-nine-node.e2e.mjs
100644 blob cc6297ab886236f2efdb3a33e9ca355c396c8860	script/test/ui/simulation-pii-r3.e2e.mjs
100644 blob 129f6db4346307e49e5cb5502b93158913b37248	script/test/undocumented-routes.txt
100644 blob 412074e3a0b02af800330352f1b181c0a2d3f25c	script/xaccount.example
100644 blob 4f02652a1c86aa0ed4f41a5cf47834b5e2ee82ea	script/xcontainers.ps1
100755 blob 828e1b9c426e3eddbec1184f715bb4f72a56cf95	script/xcontainers.sh
100644 blob 38f20d782b03ae80b5bbe3719159df7eabed1d43	script/xdev.ps1
100755 blob 29bd38d6524a32fa746547f0b208ec135c6d5219	script/xdev.sh
100644 blob d8f2b78d6e72f7ababc9000338f3e4fe7a444bc3	script/xinfra.ps1
100755 blob 184fb96089c00c1574282c1d46a0e78cd50fc3ea	script/xinfra.sh
```

## 2. 关键修复/冻结文件内容 SHA-256（git cat-file blob | sha256sum）

| 路径 | blob (git) | 内容 sha256 | 与源分支一致性 |
|---|---|---|---|
| deliverable/core/script/build.sh | c8de719931ed5ae72bbc25a16d5712871b5f8159 | f91243330d61f908fab590126904a986e472592469603743200a09b287cde74f | blob 同 4397cc8 |
| deliverable/connectivity/script/build.sh | a0a256044e7627142f035402ca475767fd1df1d0 | b32d7d2213e4524436b992456532c8bec4789080b38d170c80c81ebda9045ea9 | blob 同 4397cc8 |
| deliverable/webconsole/script/build.sh | bd86c372a147b58cb4c34977f17a9fb423eb854b | 735dd59ac51be802b3fe6e93b10c81961885c4fc72abd9c35c3516c48742197c | blob 同 4397cc8 |
| deliverable/edgeruntime/script/build.sh | c8de719931ed5ae72bbc25a16d5712871b5f8159 | f91243330d61f908fab590126904a986e472592469603743200a09b287cde74f | blob 同 4397cc8 |
| script/deploy/install-edge.sh | 6d4252c06381155826b1ae70e78f3d96f29cfbd6 | f58eb313d3eb8100f1b27003f5f750d418892e523986cb1457a16aa58b633d4a | blob 同 c4001e2 |
| script/xinfra.sh | 184fb96089c00c1574282c1d46a0e78cd50fc3ea | fbd6ef64e022fcfffde02aeca213a9f8a257a61407f8a6a8367423f55df1b913 | blob 同 c4001e2 |
| script/test/deploy/edge-schema-install.test.sh | 966da25aa8ac3c50dc4dfee0539313828de1539c | 607975ba64a302441186afde251be516bbe59f4680d4ad27160ca531f8680159 | blob 同 c4001e2 |
| script/test/run.sh | 9821eec3700c1410c7ce1d628a2d80837daa0e22 | ceeeffbae1bf7943c521e4b8c207b507c92c6fa6186ead54119c0b385772df8c | blob 同 f04975a |
| script/test/ui/simulation-nine-node.e2e.mjs | 32f04c9aa17874b19cf7bae417364971bb523298 | 9981734ff551099b7a220b48d120543379b9fe3c8c1ed443af5719275bf566b5 | blob 同 b3062184 |
| script/test/deploy/build-gitcommitid.test.sh | d36d429c98aed7fbc9d0a91f98b02661b298e7a0 | 8fac7fac0fbe5c1ce6c1666e3c819e2596aadbb8fd9311eaf817145554866a46 | blob 同 46c3050 |
| deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationUserRefMasker.java | e7c2387fb4f085a68cce35d6d00522cff612db7a | e958383cd051eb499a14cdaf31c4c95a7650f21fec81bea7915517261fff331a | blob 同 f04975a |
| deliverable/core/src/application/src/main/java/com/sconnect/server/controller/SimulationController.java | fa5bea63c16b90d400f9f28ae4ae37de4a5d711e | 05a1ea0be16507d20746dc2d5d7018b4f51fd309b7c20fb679b78866396f87c7 | blob 同 f04975a |
| deliverable/core/src/application/src/main/java/com/sconnect/server/service/simulation/SimulationService.java | 58bc1d0ea23ad31497adce8d5b7681af602a3377 | b9ca5e3311fdcc800fc4f16c88e62e409fc3bf7700a134d45cfab3d2f10e808f | blob 同 f04975a |
| deliverable/webconsole/src/apps/console/src/views/preview/mask-account.ts | db547f728361da8dbd712f30321986e74ae3f1b6 | 0b7c7f534f9a1fb8493390ddcc56971ba9b8002c931312cf0e43ec57b3fb1a17 | blob 同 f04975a |
| deliverable/webconsole/src/apps/console/src/views/preview/simulation.vue | 47f523e2b55d503088b8c657368fd8259d380d19 | 9380ecc37a6fc19071fcda07d22db6035ac554daa774d5367a82358d60d91939 | blob 同 f04975a |
| deliverable/core/src/application/src/test/java/com/sconnect/server/controller/SimulationControllerPiiMaskingTest.java | ae8b4ba8909a33a85d89b81706d7c4b97a8b8fe4 | 2228f0abbd38b000049df68e299fd02fc00c1ca8f8ba5ef79ed5b48cbb812de6 | 见 run-1.md §5 清单核对 |
| deliverable/core/src/application/src/test/java/com/sconnect/server/controller/SimulationControllerRunIdCorrelationTest.java | 1afb1d6e108bb97ec9f3b78e7e1b0a8f5b7f4447 | 0d82782825b34502042c8633e78bdad039981645fe88a6bcadd52b7bebf357a0 | 见 run-1.md §5 清单核对 |
| script/test/simulation-runid-pii-r3.test.mjs | 8b30b35498771b53b6e46939baccbeb1d97ba806 | 6881e5591d2442c78ec4c5f9dce6ff2f54e5c8f4510ffb4f9bd2d3047158284b | 见 run-1.md §5 清单核对 |
| script/test/ui/simulation-pii-r3.e2e.mjs | cc6297ab886236f2efdb3a33e9ca355c396c8860 | 2ae4968a484d37d6e02dec5c504861778216122042d49294aefa4724bae74532 | 见 run-1.md §5 清单核对 |
