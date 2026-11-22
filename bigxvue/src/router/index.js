import { createRouter, createWebHashHistory } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { useDictStore } from '@/stores/dict'

const routes = [
  {
    path: '/login',
    name: 'Login',
    component: () => import('@/views/Login.vue'),
    meta: { title: '登录', public: true }
  },
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    redirect: '/dashboard',
    children: [
      {
        path: 'dashboard',
        name: 'Dashboard',
        component: () => import('@/views/Dashboard.vue'),
        meta: { title: '首页', icon: 'Odometer' }
      },
      {
        path: 'product',
        name: 'Product',
        component: () => import('@/views/ProductList.vue'),
        meta: { title: '产品管理', icon: 'Goods', group: '业务管理', permission: 'business:product:view' }
      },
      {
        path: 'order',
        name: 'Order',
        component: () => import('@/views/OrderList.vue'),
        meta: { title: '订单管理', icon: 'Tickets', group: '业务管理', permission: 'business:order:view' }
      },
      {
        path: 'invoice',
        name: 'Invoice',
        component: () => import('@/views/InvoiceList.vue'),
        meta: { title: '发票管理', icon: 'Document', group: '业务管理', permission: 'business:invoice:view' }
      },

      {
        path: 'auth/user',
        name: 'AuthUser',
        component: () => import('@/views/auth/UserList.vue'),
        meta: { title: '用户管理', icon: 'User', group: '系统管理', permission: 'auth:user:list' }
      },
      {
        path: 'auth/role',
        name: 'AuthRole',
        component: () => import('@/views/auth/RoleList.vue'),
        meta: { title: '角色管理', icon: 'UserFilled', group: '系统管理', permission: 'auth:role:list' }
      },
      {
        path: 'auth/perm',
        name: 'AuthPerm',
        component: () => import('@/views/auth/PermList.vue'),
        meta: { title: '权限码管理', icon: 'Lock', group: '系统管理', permission: 'auth:perm:list' }
      },
      {
        path: 'auth/menu',
        name: 'AuthMenu',
        component: () => import('@/views/auth/MenuList.vue'),
        meta: { title: '菜单管理', icon: 'Menu', group: '系统管理', permission: 'auth:menu:list' }
      },
      {
        path: 'auth/dept',
        name: 'AuthDept',
        component: () => import('@/views/auth/DeptList.vue'),
        meta: { title: '部门管理', icon: 'OfficeBuilding', group: '系统管理', permission: 'auth:dept:list' }
      },
      {
        path: 'auth/loginlog',
        name: 'AuthLoginLog',
        component: () => import('@/views/auth/LoginLog.vue'),
        meta: { title: '登录日志', icon: 'DocumentChecked', group: '系统管理', permission: 'auth:loginlog:list' }
      },
      {
        path: 'auth/dict',
        name: 'AuthDict',
        component: () => import('@/views/auth/DictList.vue'),
        meta: { title: '字典管理', icon: 'Collection', group: '系统管理', permission: 'auth:dict:list' }
      },

      {
        path: 'flow/definition',
        name: 'FlowDefinition',
        component: () => import('@/views/flow/DefinitionList.vue'),
        meta: { title: '流程定义', icon: 'Share', group: '流程引擎', permission: 'flow:definition:list' }
      },
      {
        path: 'flow/instance',
        name: 'FlowInstance',
        component: () => import('@/views/flow/InstanceList.vue'),
        meta: { title: '流程实例', icon: 'Connection', group: '流程引擎', permission: 'flow:instance:list' }
      },
      {
        path: 'flow/task',
        name: 'FlowTask',
        component: () => import('@/views/flow/TaskList.vue'),
        meta: { title: '待办任务', icon: 'List', group: '流程引擎', permission: 'flow:task:list' }
      },
      {
        path: 'flow/category',
        name: 'FlowCategory',
        component: () => import('@/views/flow/CategoryList.vue'),
        meta: { title: '流程分类', icon: 'Folder', group: '流程引擎', permission: 'flow:category:list' }
      },
      {
        path: 'flow/template',
        name: 'FlowTemplate',
        component: () => import('@/views/flow/TemplateList.vue'),
        meta: { title: '审批模板', icon: 'Document', group: '流程引擎', permission: 'flow:template:list' }
      },
      {
        path: 'flow/form',
        name: 'FlowForm',
        component: () => import('@/views/flow/FormList.vue'),
        meta: { title: '表单定义', icon: 'EditPen', group: '流程引擎', permission: 'flow:form:list' }
      },
      {
        path: 'flow/group',
        name: 'FlowGroup',
        component: () => import('@/views/flow/GroupList.vue'),
        meta: { title: '候选组', icon: 'UserFilled', group: '流程引擎', permission: 'flow:group:list' }
      },
      {
        path: 'flow/log',
        name: 'FlowLog',
        component: () => import('@/views/flow/FlowLog.vue'),
        meta: { title: '操作日志', icon: 'DocumentChecked', group: '流程引擎', permission: 'flow:log:list' }
      },

      {
        path: 'quartz/job',
        name: 'QuartzJob',
        component: () => import('@/views/quartz/JobList.vue'),
        meta: { title: '定时任务', icon: 'Timer', group: '调度中心', permission: 'quartz:job:list' }
      },
      {
        path: 'quartz/log',
        name: 'QuartzLog',
        component: () => import('@/views/quartz/ExecutionLog.vue'),
        meta: { title: '执行日志', icon: 'DocumentChecked', group: '调度中心', permission: 'quartz:job:list' }
      }
    ]
  },
  {
    path: '/:pathMatch(.*)*',
    name: 'NotFound',
    component: () => import('@/views/NotFound.vue'),
    meta: { public: true }
  }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const authStore = useAuthStore()

  if (to.meta.public) {
    next()
    return
  }
  if (!authStore.isLoggedIn) {
    next({ path: '/login', query: { redirect: to.fullPath } })
    return
  }
  if (to.meta.permission && !authStore.hasPermission(to.meta.permission)) {
    next('/dashboard')
    return
  }

  const dictStore = useDictStore()
  if (Object.keys(dictStore.items).length === 0) {
    dictStore.loadAll().catch(() => {})
  }

  next()
})

export default router