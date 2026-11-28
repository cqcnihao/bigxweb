# web-flow API 使用示例

> **生成时间**：2026-06-11  
> **API 版本**：v2.0  
> **基础 URL**：`http://localhost:8094`

---

## 📋 目录

- [认证说明](#认证说明)
- [流程任务管理](#流程任务管理)
- [流程实例管理](#流程实例管理)
- [流程定义管理](#流程定义管理)
- [通用响应格式](#通用响应格式)

---

## 🔐 认证说明

所有接口需要在请求头中携带 Token：

```http
Authorization: your-token-here
```

获取 Token 方式（通过 Sa-Token 认证系统）：
```bash
POST /auth/login
Content-Type: application/json

{
  "username": "admin",
  "password": "123456"
}
```

---

## 📝 流程任务管理

### 1. 完成任务（审批）

**接口**：`POST /flow/task/complete`

**权限**：`flow:task:complete`

**请求示例 1 - 同意**：
```bash
curl -X POST "http://localhost:8094/flow/task/complete?userId=1001&userName=张三" \
  -H "Authorization: your-token" \
  -H "Content-Type: application/json" \
  -d '{
    "taskId": "12345",
    "action": "approve",
    "comment": "同意申请",
    "variables": {
      "approved": true
    }
  }'
```

**请求示例 2 - 拒绝**：
```bash
curl -X POST "http://localhost:8094/flow/task/complete?userId=1001&userName=张三" \
  -H "Authorization: your-token" \
  -H "Content-Type: application/json" \
  -d '{
    "taskId": "12345",
    "action": "reject",
    "comment": "不符合要求，请重新提交"
  }'
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": null
}
```

**失败响应**：
```json
{
  "code": "400",
  "msg": "任务不存在",
  "data": null
}
```

**字段说明**：
| 字段 | 类型 | 必填 | 说明 | 示例 |
|------|------|------|------|------|
| taskId | String | ✅ | 任务ID | "12345" |
| action | String | ✅ | 操作类型：approve/reject | "approve" |
| comment | String | ❌ | 审批意见 | "同意申请" |
| attachment | String | ❌ | 附件路径 | "/uploads/file.pdf" |
| variables | Object | ❌ | 流程变量 | {"approved": true} |

---

### 2. 转办任务

**接口**：`POST /flow/task/transfer`

**权限**：`flow:task:transfer`

**请求示例**：
```bash
curl -X POST "http://localhost:8094/flow/task/transfer?userId=1001&userName=张三" \
  -H "Authorization: your-token" \
  -H "Content-Type: application/json" \
  -d '{
    "taskId": "12345",
    "targetAssignee": "1002",
    "targetAssigneeName": "李四",
    "reason": "工作繁忙，无法及时处理"
  }'
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": null
}
```

**字段说明**：
| 字段 | 类型 | 必填 | 说明 | 示例 |
|------|------|------|------|------|
| taskId | String | ✅ | 任务ID | "12345" |
| targetAssignee | String | ✅ | 目标办理人ID | "1002" |
| targetAssigneeName | String | ❌ | 目标办理人姓名 | "李四" |
| reason | String | ❌ | 转办原因 | "工作繁忙" |

---

### 3. 拾取任务

**接口**：`POST /flow/task/{taskId}/claim`

**权限**：`flow:task:claim`

**请求示例**：
```bash
curl -X POST "http://localhost:8094/flow/task/12345/claim?userId=1001&userName=张三" \
  -H "Authorization: your-token"
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": null
}
```

---

### 4. 查询待办任务

**接口**：`GET /flow/task/pending/page`

**权限**：`flow:task:pending`

**请求示例**：
```bash
curl -X GET "http://localhost:8094/flow/task/pending/page?pageNum=1&pageSize=10&assignee=1001" \
  -H "Authorization: your-token"
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": {
    "records": [
      {
        "id": 1,
        "taskId": "12345",
        "taskName": "部门经理审批",
        "assignee": "1001",
        "assigneeName": "张三",
        "flowInstanceId": 100,
        "status": 2,
        "startTime": "2026-06-11T10:00:00",
        "createTime": "2026-06-11T09:00:00"
      }
    ],
    "total": 5,
    "pages": 1,
    "current": 1,
    "size": 10
  }
}
```

**字段说明**：
| 参数 | 类型 | 必填 | 说明 | 示例 |
|------|------|------|------|------|
| pageNum | Integer | ❌ | 页码，默认1 | 1 |
| pageSize | Integer | ❌ | 每页大小，默认10，最大200 | 10 |
| assignee | String | ✅ | 办理人ID | "1001" |

---

## 🚀 流程实例管理

### 1. 启动流程实例

**接口**：`POST /flow/instance/start`

**权限**：`flow:instance:start`

**请求示例**：
```bash
curl -X POST "http://localhost:8094/flow/instance/start" \
  -H "Authorization: your-token" \
  -H "Content-Type: application/json" \
  -d '{
    "flowDefinitionId": 1,
    "businessKey": "ORDER-2026-001",
    "title": "张三的请假申请",
    "startUserId": 1001,
    "startUserName": "张三",
    "variables": {
      "days": 3,
      "reason": "个人事务",
      "startDate": "2026-06-15",
      "endDate": "2026-06-17"
    }
  }'
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": {
    "id": 100,
    "flowDefinitionId": 1,
    "processInstanceId": "proc-inst-12345",
    "businessKey": "ORDER-2026-001",
    "title": "张三的请假申请",
    "startUserId": 1001,
    "startUserName": "张三",
    "status": 1,
    "startTime": "2026-06-11T10:00:00",
    "createTime": "2026-06-11T10:00:00"
  }
}
```

**字段说明**：
| 字段 | 类型 | 必填 | 说明 | 示例 |
|------|------|------|------|------|
| flowDefinitionId | Long | ✅ | 流程定义ID | 1 |
| businessKey | String | ❌ | 业务主键 | "ORDER-2026-001" |
| title | String | ✅ | 流程标题 | "张三的请假申请" |
| startUserId | Long | ❌ | 发起人ID | 1001 |
| startUserName | String | ❌ | 发起人姓名 | "张三" |
| variables | Object | ❌ | 流程变量 | {"days": 3} |

---

### 2. 终止流程实例

**接口**：`POST /flow/instance/{id}/terminate`

**权限**：`flow:instance:terminate`

**请求示例**：
```bash
curl -X POST "http://localhost:8094/flow/instance/100/terminate?reason=申请人撤回" \
  -H "Authorization: your-token"
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": null
}
```

---

### 3. 查询我的流程实例

**接口**：`GET /flow/instance/my`

**权限**：`flow:instance:list`

**请求示例**：
```bash
curl -X GET "http://localhost:8094/flow/instance/my?pageNum=1&pageSize=10&startUserId=1001" \
  -H "Authorization: your-token"
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": {
    "records": [
      {
        "id": 100,
        "flowDefinitionId": 1,
        "title": "张三的请假申请",
        "status": 1,
        "statusText": "进行中",
        "startTime": "2026-06-11T10:00:00",
        "createTime": "2026-06-11T10:00:00"
      }
    ],
    "total": 10,
    "pages": 1,
    "current": 1,
    "size": 10
  }
}
```

---

## 📊 流程定义管理

### 1. 发布流程定义

**接口**：`POST /flow/definition/{id}/publish`

**权限**：`flow:definition:publish`

**请求示例**：
```bash
curl -X POST "http://localhost:8094/flow/definition/1/publish" \
  -H "Authorization: your-token"
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": null
}
```

---

### 2. 上传 BPMN 文件

**接口**：`POST /flow/definition/upload`

**权限**：`flow:definition:create`

**请求示例**：
```bash
curl -X POST "http://localhost:8094/flow/definition/upload" \
  -H "Authorization: your-token" \
  -F "file=@leave-process.bpmn" \
  -F "flowCode=LEAVE" \
  -F "flowName=请假流程" \
  -F "category=oa"
```

**成功响应**：
```json
{
  "code": "200",
  "msg": "success",
  "data": {
    "id": 1,
    "flowCode": "LEAVE",
    "flowName": "请假流程",
    "category": "oa",
    "status": 0,
    "bpmnFilePath": "./data/flow/bpmn/leave-process.bpmn"
  }
}
```

---

## 📦 通用响应格式

所有接口统一返回 `Result<T>` 格式：

```json
{
  "code": "200",      // 状态码：200-成功，其他-失败
  "msg": "success",   // 消息描述
  "data": {...}       // 数据内容，可能为 null
}
```

### 常见状态码

| 状态码 | 说明 | 示例场景 |
|--------|------|----------|
| 200 | 成功 | 操作成功完成 |
| 400 | 参数错误 | 缺少必填参数、参数格式错误 |
| 401 | 未认证 | Token 无效或过期 |
| 403 | 无权限 | 没有操作权限、越权访问 |
| 404 | 资源不存在 | 任务/流程不存在 |
| 500 | 服务器错误 | 系统内部错误 |

---

## 🔍 Swagger UI

访问在线 API 文档进行测试：

**URL**：`http://localhost:8094/swagger-ui.html`

**功能**：
- ✅ 查看所有接口列表
- ✅ 在线测试接口
- ✅ 查看 DTO 字段说明和示例
- ✅ 导出 OpenAPI 规范

---

## 💡 使用建议

### 1. 错误处理

建议在客户端实现统一的错误处理：

```javascript
// JavaScript 示例
async function callApi(url, options) {
  try {
    const response = await fetch(url, options);
    const result = await response.json();
    
    if (result.code === '200') {
      return result.data;
    } else {
      throw new Error(result.msg || '请求失败');
    }
  } catch (error) {
    console.error('API 调用失败:', error);
    throw error;
  }
}
```

### 2. 分页查询

所有列表接口支持分页，建议：
- 默认 pageSize: 10
- 最大 pageSize: 200
- 使用 pageNum 进行翻页

### 3. 权限控制

确保用户有相应权限后再调用接口：
- 前端根据用户角色显示/隐藏按钮
- 后端通过 `@SaCheckPermission` 验证权限

---

**文档版本**：v1.0  
**最后更新**：2026-06-11  
**维护者**：BigWeb团队
