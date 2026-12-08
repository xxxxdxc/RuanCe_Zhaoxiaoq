import type { RouteRecordRaw } from 'vue-router';

import { useUserStore } from '@vben/stores';
import { SIMULATION_ENGINEER } from '#/utils/simulation-access';

const page = () => import('#/views/preview/simulation.vue');
const routes: RouteRecordRaw[] = [
  {
    name: 'Simulation',
    path: '/simulation',
    redirect: () =>
      useUserStore().userInfo?.roles?.includes(SIMULATION_ENGINEER)
        ? '/simulation/run'
        : '/simulation/permissions',
    meta: {
      title: '仿真工作台',
      icon: 'lucide:layout-dashboard',
      order: 1,
      authority: [SIMULATION_ENGINEER, 'TENANT_ADMIN'],
    },
    children: [
      {
        name: 'SimulationRun',
        path: 'run',
        alias: ['/dev/simulation', '/dev/entrance', '/simulation/workspace'],
        component: page,
        meta: {
          title: '电网仿真',
          icon: 'lucide:zap',
          authority: [SIMULATION_ENGINEER],
        },
      },
      {
        name: 'SimulationPermissions',
        path: 'permissions',
        component: page,
        meta: {
          title: '仿真权限授权',
          icon: 'lucide:shield-check',
          authority: ['TENANT_ADMIN'],
        },
      },
    ],
  },
];
export default routes;
