/**
 * F1：按需图标注册表
 * <p>
 * 原 main.js 全量注册所有图标；但以下三处通过字符串名动态解析图标
 * （<component :is="iconName">），无法被 unplugin 按需引入覆盖：
 *  - MainLayout.vue：路由 meta.icon 与分组图标
 *  - Dashboard.vue：统计卡片图标
 *  - MenuList.vue：菜单行图标（值来自菜单数据）
 * 因此这里显式按名引入这些图标并导出映射，替代全量注册（tree-shaking 后体积远小于全包）。
 */
import {
  Odometer,
  Goods,
  Tickets,
  Document,
  User,
  UserFilled,
  Lock,
  Menu,
  OfficeBuilding,
  DocumentChecked,
  Collection,
  Share,
  Connection,
  List,
  Folder,
  EditPen,
  MagicStick,
  Timer,
  DataAnalysis,
  Clock,
  TopRight,
  Switch,
  Avatar,
  Star,
  CircleCheck,
  Bell,
  Link,
  Setting,
  Filter,
  Monitor,
  ArrowDown,
  Fold,
  Expand,
  Calendar,
  Suitcase,
  Memo,
  Upload
} from '@element-plus/icons-vue'

export const iconMap = {
  Odometer,
  Goods,
  Tickets,
  Calendar,
  Suitcase,
  Memo,
  Upload,
  Document,
  User,
  UserFilled,
  Lock,
  Menu,
  OfficeBuilding,
  DocumentChecked,
  Collection,
  Share,
  Connection,
  List,
  Folder,
  EditPen,
  MagicStick,
  Timer,
  DataAnalysis,
  Clock,
  TopRight,
  Switch,
  Avatar,
  Star,
  CircleCheck,
  Bell,
  Link,
  Setting,
  Filter,
  Monitor,
  ArrowDown,
  Fold,
  Expand
}
