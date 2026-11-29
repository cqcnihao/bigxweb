-- =====================================================
-- sys_dept 标准组织架构铺底数据（幂等：INSERT IGNORE + dept_code 唯一键）
-- 前置数据：1 总公司(ROOT) / 2 北京分公司(BJFB) / 3 北京信息管理部(BJXXGLB)
-- 层级：
--   总公司
--   ├── 北京分公司
--   │   ├── 技术研发中心（平台研发部/测试部/运维部）
--   │   ├── 产品设计部 / 北京信息管理部 / 市场营销部 / 人力资源部 / 财务部 / 行政部
--   ├── 上海分公司（技术研发部/市场部/运营部）
--   └── 广州分公司（交付部/客服部）
-- =====================================================

-- 1. 顶级：分公司
INSERT IGNORE INTO sys_dept (parent_id,dept_name,dept_code,leader,phone,email,sort,status) VALUES
(1,'上海分公司','SHFB','','','',2,1),
(1,'广州分公司','GZFB','','','',3,1);

-- 2. 二级：按父部门编码挂载
INSERT IGNORE INTO sys_dept (parent_id,dept_name,dept_code,leader,phone,email,sort,status)
SELECT p.id, t.dept_name, t.dept_code, '', '', '', t.sort, 1
FROM sys_dept p JOIN (
  SELECT 'BJFB' pcode,'技术研发中心' dept_name,'JFYJZX' dept_code,1 sort
  UNION ALL SELECT 'BJFB','产品设计部','CPSJB',2
  UNION ALL SELECT 'BJFB','市场营销部','SCYXB',4
  UNION ALL SELECT 'BJFB','人力资源部','RLZYB',5
  UNION ALL SELECT 'BJFB','财务部','CWB',6
  UNION ALL SELECT 'BJFB','行政部','XZB',7
  UNION ALL SELECT 'SHFB','上海技术研发部','SHYJB',1
  UNION ALL SELECT 'SHFB','上海市场部','SHSCB',2
  UNION ALL SELECT 'SHFB','上海运营部','SHYWB',3
  UNION ALL SELECT 'GZFB','广州交付部','GZJFB',1
  UNION ALL SELECT 'GZFB','广州客服部','GZKFB',2
) t ON p.dept_code = t.pcode;

-- 3. 三级：技术研发中心下的部门
INSERT IGNORE INTO sys_dept (parent_id,dept_name,dept_code,leader,phone,email,sort,status)
SELECT p.id, t.dept_name, t.dept_code, '', '', '', t.sort, 1
FROM sys_dept p JOIN (
  SELECT 'JFYJZX' pcode,'平台研发部' dept_name,'PTYJB' dept_code,1 sort
  UNION ALL SELECT 'JFYJZX','测试部','CSB',2
  UNION ALL SELECT 'JFYJZX','运维部','YWB',3
) t ON p.dept_code = t.pcode;

-- 4. 四级：平台研发部下的技术组
INSERT IGNORE INTO sys_dept (parent_id,dept_name,dept_code,leader,phone,email,sort,status)
SELECT p.id, t.dept_name, t.dept_code, '', '', '', t.sort, 1
FROM sys_dept p JOIN (
  SELECT 'PTYJB' pcode,'前端开发组' dept_name,'QDKFZ' dept_code,1 sort
  UNION ALL SELECT 'PTYJB','后端开发组','HDKFZ',2
  UNION ALL SELECT 'PTYJB','大数据组','DSJZ',3
  UNION ALL SELECT 'PTYJB','算法组','SFZ',4
) t ON p.dept_code = t.pcode;

-- 5. 三级扩展：产品设计部/市场营销部/人力资源部/财务部下的组
INSERT IGNORE INTO sys_dept (parent_id,dept_name,dept_code,leader,phone,email,sort,status)
SELECT p.id, t.dept_name, t.dept_code, '', '', '', t.sort, 1
FROM sys_dept p JOIN (
  SELECT 'CPSJB' pcode,'UI设计组' dept_name,'UISJZ' dept_code,1 sort
  UNION ALL SELECT 'CPSJB','交互设计组','JHSJZ',2
  UNION ALL SELECT 'SCYXB','品牌推广组','PPTGZ',1
  UNION ALL SELECT 'SCYXB','渠道销售组','QDXSZ',2
  UNION ALL SELECT 'RLZYB','招聘培训组','ZPPXZ',1
  UNION ALL SELECT 'RLZYB','薪酬绩效组','XCJXZ',2
  UNION ALL SELECT 'CWB','会计核算组','KJHSZ',1
  UNION ALL SELECT 'CWB','资金管理组','ZJGLZ',2
) t ON p.dept_code = t.pcode;

-- 6. 顶级扩展：成都/深圳分公司及其下属部门
INSERT IGNORE INTO sys_dept (parent_id,dept_name,dept_code,leader,phone,email,sort,status) VALUES
(1,'成都分公司','CDFB','','','',4,1),
(1,'深圳分公司','SZFB','','','',5,1);

INSERT IGNORE INTO sys_dept (parent_id,dept_name,dept_code,leader,phone,email,sort,status)
SELECT p.id, t.dept_name, t.dept_code, '', '', '', t.sort, 1
FROM sys_dept p JOIN (
  SELECT 'CDFB' pcode,'成都研发部' dept_name,'CDYFB' dept_code,1 sort
  UNION ALL SELECT 'CDFB','成都客服部','CDKFB',2
  UNION ALL SELECT 'SZFB','深圳交付部','SZJFB',1
  UNION ALL SELECT 'SZFB','深圳实施部','SZSSB',2
) t ON p.dept_code = t.pcode;

-- 7. 数据权限字段（仅首次执行；列已存在时此句报错可忽略）
-- ALTER TABLE sys_dept ADD COLUMN data_scope tinyint NOT NULL DEFAULT 1 COMMENT '数据权限:1-全部 2-本部门 3-仅本人' AFTER status;
