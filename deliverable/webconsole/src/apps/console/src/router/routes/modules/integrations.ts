import type { RouteRecordRaw } from 'vue-router';

import { Authority } from '#/enums';
import { $t } from '#/locales';

const routes: RouteRecordRaw[] = [
  {
    meta: {
      authority: [Authority.TENANT_ADMIN, Authority.CUSTOMER_USER],
      icon: 'lucide:plug',
      order: 96,
      title: $t('console.menu.integration'),
    },
    name: 'Integrations',
    path: '/integrations',
    component: () => import('#/views/console/integration/list.vue'),
  },
];

export default routes;
