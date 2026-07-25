<template>
  <div class="page-container" v-loading="loading">
    <div class="profile-layout" v-if="profile.id">
      <aside class="profile-left">
        <div class="card card-accent animate-in stagger-1" style="text-align: center; position: relative;">
          <el-tag v-if="profile.problemPermission === 1" type="danger" size="small" class="admin-badge">管理员</el-tag>
          <div style="text-align:center;margin-bottom:12px">
            <el-avatar :size="80" :src="profile.avatar">
              {{ profile.account?.[0]?.toUpperCase() || '?' }}
            </el-avatar>
            <div style="margin-top:8px">
              <el-upload
                :show-file-list="false"
                :before-upload="beforeAvatarUpload"
                :http-request="handleAvatarUpload"
                accept="image/*"
              >
                <el-button size="small">更换头像</el-button>
              </el-upload>
            </div>
          </div>
          <h2 class="brand-text" style="font-size: 22px; margin: 8px 0 4px;">{{ profile.account }}</h2>
          <p class="online-status" :class="{ online: profile.online }">
            <span class="online-dot"></span>
            {{ profile.online ? '在线' : '离线' }}
          </p>
          <p style="color: var(--color-muted); font-size: 12px;" v-if="profile.createTime">注册于 {{ new Date(profile.createTime).toLocaleDateString('zh-CN') }}</p>
          <p style="color: var(--color-muted); font-size: 12px;" v-if="profile.lastActive">最近活跃 {{ formatTime(profile.lastActive) }}</p>
        </div>
        <div class="card animate-in stagger-2" style="margin-top: var(--spacing-gap);">
          <h3>API Key</h3>
          <p style="font-size:12px;color:var(--color-muted);margin-bottom:8px;">用于第三方工具 / CLI 鉴权，通过 Bearer Token 传递</p>
          <div class="api-key-row">
            <el-input :model-value="apiKeyDisplay" readonly size="small" style="flex:1;">
              <template #suffix>
                <el-button size="small" text @click="copyApiKey" style="height:22px;">
                  <span v-if="!apiKeyCopied">复制</span>
                  <span v-else style="color:var(--color-success);">已复制</span>
                </el-button>
              </template>
            </el-input>
          </div>
          <el-button size="small" type="primary" @click="handleRegenerateApiKey" :loading="regeneratingApiKey" style="margin-top:8px;width:100%;">
            重新生成
          </el-button>
        </div>
        <div class="card animate-in stagger-2" style="margin-top: var(--spacing-gap);">
          <h3>基本信息</h3>
          <div class="info-list">
            <div class="info-row"><span>性别</span><span>{{ profile.gender || '未设置' }}</span></div>
            <div class="info-row"><span>国籍</span><span>{{ profile.nationality || '未设置' }}</span></div>
            <div class="info-row"><span>团队</span><span>{{ profile.teamGroup || '未设置' }}</span></div>
            <div class="info-row"><span>生日</span><span>{{ profile.birthday || '未设置' }}</span></div>
            <div class="info-row" v-if="profile.githubUrl"><span>GitHub</span><span><a :href="`https://github.com/${profile.githubUrl}`" target="_blank" rel="noopener" class="profile-link">{{ profile.githubUrl }}</a></span></div>
            <div class="info-row" v-if="profile.codeforcesHandle"><span>Codeforces</span><span><a :href="`https://codeforces.com/profile/${profile.codeforcesHandle}`" target="_blank" rel="noopener" class="profile-link">{{ profile.codeforcesHandle }}</a></span></div>
          </div>
        </div>
        <div class="card animate-in stagger-3" style="margin-top: var(--spacing-gap);">
          <h3>编辑资料</h3>
          <el-form :model="editForm" label-position="top" size="small">
            <el-form-item label="性别"><el-select v-model="editForm.gender" style="width: 100%;"><el-option label="男" value="男" /><el-option label="女" value="女" /><el-option label="其他" value="其他" /></el-select></el-form-item>
            <el-form-item label="国籍"><el-input v-model="editForm.nationality" /></el-form-item>
            <el-form-item label="团队"><el-input v-model="editForm.teamGroup" /></el-form-item>
            <el-form-item label="生日"><el-date-picker v-model="editForm.birthday" type="date" style="width: 100%;" value-format="YYYY-MM-DD" /></el-form-item>
            <el-form-item label="技能标签">
              <div class="skills-tags">
                <el-tag v-for="(t,i) in skillList" :key="i" closable size="small" @close="skillList.splice(i,1)">{{ t }}</el-tag>
              </div>
              <el-input v-model="skillInput" size="small" placeholder="输入技能后回车，如：Java, 算法" @keydown.enter.prevent="addSkill" @blur="addSkill" />
            </el-form-item>
            <el-form-item label="GitHub"><el-input v-model="editForm.githubUrl" placeholder="GitHub 用户名" /></el-form-item>
            <el-form-item label="Codeforces"><el-input v-model="editForm.codeforcesHandle" placeholder="Codeforces 用户名" /></el-form-item>
            <el-button type="primary" size="small" @click="handleUpdate" :loading="updating" style="width: 100%;">保存</el-button>
          </el-form>
          <el-divider />
          <h3>修改密码</h3>
          <el-form :model="pwdForm" label-position="top" size="small">
            <el-form-item label="原密码"><el-input v-model="pwdForm.oldPassword" type="password" show-password /></el-form-item>
            <el-form-item label="新密码"><el-input v-model="pwdForm.newPassword" type="password" show-password /></el-form-item>
            <el-button size="small" @click="handleChangePwd" :loading="changingPwd" style="width: 100%;">修改密码</el-button>
          </el-form>
        </div>
      </aside>
      <section class="profile-main">
        <div class="card">
          <div class="nav-links">
            <button v-for="t in tabs" :key="t.key" class="nav-link-card" :class="{ active: activeTab === t.key }" @click="activeTab = t.key; onTabChange(t.key)">{{ t.label }}</button>
          </div>
        </div>
        <template v-if="activeTab === 'submissions'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <h3>提交日历</h3>
            <Heatmap :history="history" />
            <div class="heatmap-legend">
              <span>Less</span>
              <span class="legend-swatch" style="background:#ebedf0"></span>
              <span class="legend-swatch" style="background:#9be9a8"></span>
              <span class="legend-swatch" style="background:#40c463"></span>
              <span class="legend-swatch" style="background:#30a14e"></span>
              <span class="legend-swatch" style="background:#216e39"></span>
              <span>More</span>
            </div>
          </div>
          <div class="card" style="margin-top: var(--spacing-gap);">
            <h3>我的提交</h3>
            <el-table :data="recentSubmissions" stripe size="small" style="width: 100%;" @row-click="(row) => $router.push(`/submission/${row.id}`)" v-loading="subsLoading">
              <el-table-column label="题目" min-width="120"><template #default="{ row }"><router-link :to="`/problem/${row.problemId}`">#{{ row.problemId }}</router-link></template></el-table-column>
              <el-table-column label="状态" width="100"><template #default="{ row }"><el-tag :type="subStatusType(row.status)" size="small">{{ row.status }}</el-tag></template></el-table-column>
              <el-table-column label="语言" width="80"><template #default="{ row }">{{ langLabel(row.language) }}</template></el-table-column>
              <el-table-column label="时间" width="160"><template #default="{ row }">{{ formatTime(row.submitTime) }}</template></el-table-column>
            </el-table>
            <div class="pagination-bar" v-if="subPages > 1" style="margin-top:12px">
              <el-pagination background small layout="prev, pager, next" :total="subTotal" :page-size="20" v-model:current-page="subPage" @current-change="fetchSubmissions" />
            </div>
          </div>
        </template>
        <template v-if="activeTab === 'posts'">
          <div class="card" style="margin-top: var(--spacing-gap);" v-if="userPosts.length === 0" v-loading="postsLoading">
            <div class="empty-state">暂无帖子</div>
          </div>
          <div v-for="p in userPosts" :key="p.id" class="card post-card-item" style="margin-top: var(--spacing-gap);" @click="$router.push(`/discussion/${p.id}`)">
            <div class="post-card-top">
              <span class="pp-type" :class="p.type">{{ typeLabel(p.type) }}</span>
              <span class="post-card-time">{{ formatTime(p.createTime) }}</span>
            </div>
            <div class="post-card-title">{{ p.title }}</div>
            <div class="post-card-meta">❤️ {{ p.likeCount || 0 }} · 💬 {{ p.commentCount || 0 }}</div>
          </div>
          <div class="pagination-bar" v-if="postPages > 1" style="margin-top:12px">
            <el-pagination background small layout="prev, pager, next" :total="postTotal" :page-size="10" v-model:current-page="postPage" @current-change="fetchUserPosts" />
          </div>
        </template>
        <template v-if="activeTab === 'articles'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <div class="bookmark-subnav">
              <span class="bookmark-subnav-item" :class="{ active: articleTab === 'PUBLISHED' }" @click="articleTab = 'PUBLISHED'; articlePage = 1; fetchUserArticles()">发布中</span>
              <span class="bookmark-subnav-item" :class="{ active: articleTab === 'PENDING_REVIEW' }" @click="articleTab = 'PENDING_REVIEW'; articlePage = 1; fetchUserArticles()">待审核</span>
              <span class="bookmark-subnav-item" :class="{ active: articleTab === 'DRAFT' }" @click="articleTab = 'DRAFT'; articlePage = 1; fetchUserArticles()">草稿</span>
              <span class="bookmark-subnav-item" :class="{ active: articleTab === 'HIDDEN' }" @click="articleTab = 'HIDDEN'; articlePage = 1; fetchUserArticles()">下架</span>
            </div>

            <div v-if="userArticles.length === 0" v-loading="articlesLoading" class="empty-state">{{ articleEmptyText }}</div>
            <div v-for="a in userArticles" :key="a.id" class="card post-card-item" style="margin-top: 12px; position: relative;" @click="openArticle(a)">
              <div class="post-card-top">
                <span class="pp-type" :style="{ background: articleStatusColor(a.status), color: '#fff' }">{{ articleStatusLabel(a.status) }}</span>
                <span class="post-card-time">{{ formatTime(a.createTime) }}</span>
              </div>
              <div class="post-card-title">{{ a.title }}</div>
              <div class="post-card-meta">👁 {{ a.viewCount || 0 }} · ❤️ {{ a.likeCount || 0 }} · 💬 {{ a.commentCount || 0 }}</div>
              <el-button v-if="a.status === 'PUBLISHED'" size="small" type="warning" plain style="position:absolute;right:12px;top:50%;transform:translateY(-50%)" @click.stop="unpublishArticle(a)">下架</el-button>
            </div>
            <div class="pagination-bar" v-if="articlePages > 1" style="margin-top:12px">
              <el-pagination background small layout="prev, pager, next" :total="articleTotal" :page-size="10" v-model:current-page="articlePage" @current-change="fetchUserArticles" />
            </div>
          </div>
        </template>
        <template v-if="activeTab === 'bookmarks'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <div class="bookmark-subnav">
              <span class="bookmark-subnav-item" :class="{ active: bookmarkTab === 'problems' }" @click="bookmarkTab = 'problems'; fetchBookmarks()">题目</span>
              <span class="bookmark-subnav-item" :class="{ active: bookmarkTab === 'articles' }" @click="bookmarkTab = 'articles'; fetchArticleBookmarks()">文章</span>
              <span class="bookmark-subnav-item" :class="{ active: bookmarkTab === 'resources' }" @click="bookmarkTab = 'resources'; fetchResourceBookmarks()">资料</span>
            </div>

            <!-- 题目收藏 -->
            <template v-if="bookmarkTab === 'problems'">
              <div v-if="bookmarkedProblems.length === 0" v-loading="bookmarksLoading" class="empty-state">暂无收藏的题目</div>
              <el-table :data="bookmarkedProblems" stripe v-else>
                <el-table-column label="#" width="60"><template #default="{ $index }">{{ $index + 1 }}</template></el-table-column>
                <el-table-column label="题目" min-width="200"><template #default="{ row }"><router-link :to="`/problem/${row.id}`">{{ row.title }}</router-link></template></el-table-column>
                <el-table-column label="难度" width="100"><template #default="{ row }"><el-tag v-if="row.difficulty" size="small" :type="diffType(row.difficulty)">{{ row.difficulty }}</el-tag><span v-else>-</span></template></el-table-column>
              </el-table>
            </template>

            <!-- 文章收藏 -->
            <template v-if="bookmarkTab === 'articles'">
              <div v-if="bookmarkedArticles.length === 0" v-loading="bookmarkArticlesLoading" class="empty-state">暂无收藏的文章</div>
              <div v-for="a in bookmarkedArticles" :key="a.id" class="card post-card-item" style="margin-top: 12px;" @click="$router.push(`/article/${a.id}`)">
                <h4 style="margin:0 0 6px">{{ a.title }}</h4>
                <div style="font-size:12px;color:var(--color-muted)">{{ a.author?.username || a.authorName || '用户' }} · {{ formatTime(a.createTime) }}</div>
              </div>
            </template>

            <!-- 资料收藏 -->
            <template v-if="bookmarkTab === 'resources'">
              <div v-if="bookmarkedResources.length === 0" v-loading="bookmarkResourcesLoading" class="empty-state">暂无收藏的资料</div>
              <div v-for="r in bookmarkedResources" :key="r.id" class="card post-card-item" style="margin-top: 12px;" @click="$router.push(`/resource/${r.id}`)">
                <h4 style="margin:0 0 6px">{{ r.title }}</h4>
                <div style="font-size:12px;color:var(--color-muted)">{{ r.resourceType || '资料' }} · {{ formatTime(r.createTime) }}</div>
              </div>
            </template>
          </div>
        </template>
        <template v-if="activeTab === 'intro'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
              <h3 style="margin:0">个人简介</h3>
              <el-button size="small" @click="editingIntro = !editingIntro">{{ editingIntro ? '取消编辑' : '编辑' }}</el-button>
            </div>
            <div v-if="editingIntro" style="margin-bottom: 12px;">
              <MarkdownEditor v-model="editForm.signature" :rows="8" placeholder="介绍一下自己，支持 Markdown 语法..." />
              <el-button type="primary" size="small" @click="saveIntro" :loading="updating" style="margin-top: 8px;">保存简介</el-button>
            </div>
            <div v-if="!editingIntro">
              <div v-if="profile.signature" class="intro-body">
                <MarkdownViewer :text="profile.signature" />
              </div>
              <div v-else class="empty-state">这个人很懒，什么都没写...</div>
            </div>
          </div>
        </template>
        <template v-if="activeTab === 'problemLists'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <div style="display: flex; justify-content: space-between; align-items: center; margin-bottom: 12px;">
              <h3 style="margin:0">我的题单</h3>
              <el-button size="small" type="primary" @click="openNewListDialog">新建题单</el-button>
            </div>
            <div v-if="problemLists.length === 0" v-loading="listLoading" class="empty-state">暂无题单</div>
            <div v-else v-for="pl in problemLists" :key="pl.id" style="margin-bottom: 12px;">
              <div class="card" style="cursor:pointer;" @click="viewListDetail(pl.id)">
                <div style="display: flex; justify-content: space-between; align-items: center;">
                  <div>
                    <strong>{{ pl.name }}</strong>
                    <span style="margin-left: 8px; font-size: 12px; color: var(--color-muted);">{{ pl.problemCount }} 题</span>
                    <el-tag v-if="pl.isPublic" size="small" style="margin-left: 8px;" type="success">公开</el-tag>
                    <el-tag v-else size="small" style="margin-left: 8px;">私有</el-tag>
                  </div>
                  <div @click.stop>
                    <el-button size="small" @click="openAddProblemDialog(pl.id)">加入题目</el-button>
                    <el-button size="small" @click="openEditListDialog(pl)">编辑</el-button>
                    <el-button size="small" type="danger" @click="handleDeleteList(pl.id)">删除</el-button>
                  </div>
                </div>
                <div v-if="pl.description" style="margin-top: 4px; font-size: 13px; color: var(--color-muted);">{{ pl.description }}</div>
              </div>
              <div v-if="viewingListId === pl.id" class="card" style="margin-top: 8px; margin-left: 16px;" v-loading="viewingLoading">
                <div v-if="viewingProblems.length === 0" class="empty-state" style="padding: 16px;">题单为空</div>
                <template v-else>
                  <div class="pl-table-header">
                    <span class="pl-col-drag">排序</span>
                    <span class="pl-col-title">题目</span>
                    <span class="pl-col-diff">难度</span>
                    <span class="pl-col-op">操作</span>
                  </div>
                  <draggable
                    v-model="viewingProblems"
                    item-key="itemId"
                    handle=".drag-handle"
                    @end="(evt) => handleDragEnd(pl.id, evt)"
                  >
                    <template #item="{ element: row }">
                      <div class="pl-row">
                        <span class="pl-col-drag"><span class="drag-handle" title="拖动排序">⋮⋮</span></span>
                        <span class="pl-col-title"><router-link :to="`/problem/${row.problemId}`">{{ row.title }}</router-link></span>
                        <span class="pl-col-diff"><el-tag v-if="row.difficulty" size="small" :type="diffType(row.difficulty)">{{ row.difficulty }}</el-tag></span>
                        <span class="pl-col-op"><el-button size="small" type="danger" @click="handleRemoveProblem(pl.id, row.problemId)">移除</el-button></span>
                      </div>
                    </template>
                  </draggable>
                </template>
              </div>
            </div>
          </div>
        </template>
        <template v-if="activeTab === 'following'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <div v-if="followingLoading" class="loading-list">
              <div class="loading-placeholder"></div>
            </div>
            <div v-else-if="followingList.length === 0" class="empty-state">暂无关注</div>
            <div v-else v-for="u in followingList" :key="u.userId" class="follow-row" @click="$router.push(`/profile/${u.userId}`)">
              <el-avatar :size="40" :src="u.avatar">{{ (u.username || '?')[0]?.toUpperCase() }}</el-avatar>
              <span class="follow-name">{{ u.username }}</span>
              <span class="follow-time">{{ formatTime(u.createTime) }}</span>
              <el-button size="small" @click.stop="handleUnfollow(u.userId)">取消关注</el-button>
            </div>
          </div>
        </template>
        <template v-if="activeTab === 'followers'">
          <div class="card" style="margin-top: var(--spacing-gap);">
            <div v-if="followerLoading" class="loading-list">
              <div class="loading-placeholder"></div>
            </div>
            <div v-else-if="followerList.length === 0" class="empty-state">暂无粉丝</div>
            <div v-else v-for="u in followerList" :key="u.userId" class="follow-row" @click="$router.push(`/profile/${u.userId}`)">
              <el-avatar :size="40" :src="u.avatar">{{ (u.username || '?')[0]?.toUpperCase() }}</el-avatar>
              <span class="follow-name">{{ u.username }}</span>
              <span class="follow-time">{{ formatTime(u.createTime) }}</span>
            </div>
          </div>
        </template>
        <template v-if="activeTab === 'contests'">
          <div class="card" style="margin-top: var(--spacing-gap);" v-loading="contestHistoryLoading">
            <div v-if="contestHistoryLoading" class="empty-state">加载中...</div>
            <div v-else-if="contestHistory.length === 0" class="empty-state">暂无参赛记录</div>
            <template v-else>
              <!-- 统计卡片 -->
              <div style="display:flex; gap:16px; margin-bottom: 20px; flex-wrap:wrap;">
                <div class="stat-card">
                  <div class="stat-num">{{ contestHistory.length }}</div>
                  <div class="stat-label">参赛次数</div>
                </div>
                <div class="stat-card">
                  <div class="stat-num">{{ contestBestRank }}</div>
                  <div class="stat-label">最佳排名</div>
                </div>
                <div class="stat-card">
                  <div class="stat-num">{{ contestTotalSolved }}</div>
                  <div class="stat-label">总解题数</div>
                </div>
                <div class="stat-card">
                  <div class="stat-num">{{ contestWinRate }}%</div>
                  <div class="stat-label">胜率（前30%）</div>
                </div>
              </div>
              <!-- 图表 -->
              <div ref="contestChartRef" style="width:100%;height:260px;margin-bottom:20px;" v-if="contestHistory.length > 0"></div>
              <!-- 参赛记录表格 -->
              <el-table :data="contestHistory" stripe size="small" style="width:100%;">
                <el-table-column label="比赛名称" min-width="160">
                  <template #default="{ row }">
                    <router-link :to="`/contest/${row.contestId}`">{{ row.contestTitle }}</router-link>
                  </template>
                </el-table-column>
                <el-table-column label="赛制" width="70">
                  <template #default="{ row }">{{ row.format || 'ACM' }}</template>
                </el-table-column>
                <el-table-column label="时间" width="160">
                  <template #default="{ row }">{{ formatTime(row.startTime) }}</template>
                </el-table-column>
                <el-table-column label="排名" width="100" sortable prop="rank">
                  <template #default="{ row }">
                    <span :style="{ color: row.rank === 1 ? '#f0ad4e' : (row.rank <= 3 ? '#5bc0de' : ''), fontWeight: row.rank <= 3 ? '700' : '400' }">
                      {{ row.rank > 0 ? `#${row.rank}` : '-' }}
                    </span>
                    <span style="font-size:11px;color:var(--color-muted);margin-left:4px;">/ {{ row.totalParticipants }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="解题" width="80">
                  <template #default="{ row }">{{ row.solved || 0 }}</template>
                </el-table-column>
                <el-table-column label="罚时" width="80">
                  <template #default="{ row }">{{ formatPenalty(row.penalty) }}</template>
                </el-table-column>
              </el-table>
            </template>
          </div>
        </template>
      </section>
    </div>
  </div>

  <el-dialog :title="editingListId ? '编辑题单' : '新建题单'" v-model="showListDialog" width="480px">
    <el-form :model="listForm" label-position="top">
      <el-form-item label="名称"><el-input v-model="listForm.name" placeholder="题单名称" /></el-form-item>
      <el-form-item label="描述"><el-input v-model="listForm.description" type="textarea" rows="2" placeholder="题单描述（可选）" /></el-form-item>
      <el-form-item label="公开"><el-switch v-model="listForm.isPublic" /></el-form-item>
    </el-form>
    <template #footer><el-button @click="showListDialog = false">取消</el-button><el-button type="primary" @click="handleSaveList">保存</el-button></template>
  </el-dialog>

  <el-dialog title="加入题目" v-model="showAddProblemDialog" width="500px">
    <el-input v-model="problemSearch" placeholder="搜索题目 ID 或标题..." clearable style="margin-bottom: 12px;" />
    <div style="max-height: 360px; overflow-y: auto;">
      <div v-if="filteredProblems.length === 0" class="empty-state" style="padding: 20px;">无匹配题目</div>
      <div v-for="p in filteredProblems" :key="p.id" style="display:flex; justify-content:space-between; align-items:center; padding: 8px 0; border-bottom: 1px solid var(--color-border);">
        <div>
          <router-link :to="`/problem/${p.id}`" target="_blank" style="font-size: 14px;">#{{ p.id }} {{ p.title }}</router-link>
          <el-tag v-if="p.difficulty" size="small" :type="diffType(p.difficulty)" style="margin-left: 8px;">{{ p.difficulty }}</el-tag>
          <el-tag v-for="t in (p.tags || '').split(',').filter(Boolean)" :key="t" size="small" style="margin-left: 4px;" type="info">{{ t.trim() }}</el-tag>
        </div>
        <el-button size="small" type="primary" @click="handleAddToList(p.id)" :loading="addingProblemId === p.id">加入</el-button>
      </div>
    </div>
    <template #footer><el-button @click="showAddProblemDialog = false">关闭</el-button></template>
  </el-dialog>
</template>

<script setup>
import { ref, computed, onMounted, onBeforeUnmount, watch, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/stores/user'
import { getProfile, updateProfile, changePassword, getContestHistory } from '@/api/profile'
import { getMySubmissionsPaged, getHistory } from '@/api/submission'
import { listPosts } from '@/api/discussion'
import Heatmap from '@/components/Heatmap.vue'
import MarkdownViewer from '@/components/MarkdownViewer.vue'
import MarkdownEditor from '@/components/MarkdownEditor.vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import api from '@/api/index'
import { myLists, createList, updateList, deleteList, getListDetail, removeProblem, addProblem, reorderList } from '@/api/problemlist'
import { getFollowing, getFollowers, toggleFollow } from '@/api/follow'
import draggable from 'vuedraggable'
import { listProblems } from '@/api/problem'
import { myBookmarks as myArticleBookmarks, updateArticle } from '@/api/article'
import { myBookmarks as myResourceBookmarks } from '@/api/resource'
import * as echarts from 'echarts'

const route = useRoute(); const router = useRouter(); const userStore = useUserStore()
const profile = ref({}); const history = ref([]); const recentSubmissions = ref([])
const subPage = ref(1); const subTotal = ref(0); const subPages = ref(0); const subsLoading = ref(false)
const loading = ref(true); const updating = ref(false); const changingPwd = ref(false)
const editForm = ref({ gender: '', nationality: '', teamGroup: '', birthday: '', signature: '', skills: '', githubUrl: '', codeforcesHandle: '' })
const pwdForm = ref({ oldPassword: '', newPassword: '' })
const skillList = ref([])
const skillInput = ref('')
function addSkill() {
  const t = skillInput.value.trim()
  if (t && !skillList.value.includes(t)) skillList.value.push(t)
  skillInput.value = ''
}

const activeTab = ref(route.query.tab || 'intro')
const tabs = [
  { key: 'intro', label: '个人简介' },
  { key: 'submissions', label: '我的提交' },
  { key: 'posts', label: '我的帖子' },
  { key: 'articles', label: '我的文章' },
  { key: 'bookmarks', label: '我的收藏' },
  { key: 'problemLists', label: '我的题单' },
  { key: 'following', label: '我的关注' },
  { key: 'followers', label: '我的粉丝' },
  { key: 'contests', label: '参赛记录' },
]

const userPosts = ref([])
const postsLoading = ref(false)
const postPage = ref(1); const postTotal = ref(0); const postPages = ref(0)
// 我的文章
const userArticles = ref([]); const articlesLoading = ref(false)
const articlePage = ref(1); const articleTotal = ref(0); const articlePages = ref(0)
const articleTab = ref('PUBLISHED') // PUBLISHED | DRAFT | HIDDEN

const articleEmptyText = computed(() => {
  const map = { PUBLISHED: '暂无已发布的文章', DRAFT: '暂无草稿', HIDDEN: '暂无下架文章' }
  return map[articleTab.value] || '暂无文章'
})

async function unpublishArticle(a) {
  try {
    await updateArticle(a.id, { status: 'HIDDEN' })
    ElMessage.success('已下架')
    fetchUserArticles()
  } catch (e) { console.error('下架失败:', e); ElMessage.error('下架失败') }
}

function openArticle(a) {
  if (a.status === 'DRAFT') {
    router.push(`/article/${a.id}/edit`)
  } else {
    router.push(`/article/${a.id}`)
  }
}

function articleStatusLabel(s) {
  const map = { PUBLISHED: '已发布', DRAFT: '草稿', HIDDEN: '已下架', SCHEDULED: '定时', PENDING_REVIEW: '审核中' }
  return map[s] || s || '未知'
}

function articleStatusColor(s) {
  const map = { PUBLISHED: '#22c55e', DRAFT: '#f59e0b', HIDDEN: '#9ca3af', SCHEDULED: '#3b82f6', PENDING_REVIEW: '#f97316' }
  return map[s] || '#6b7280'
}

const bookmarkedProblems = ref([])
const bookmarkedArticles = ref([])
const bookmarkedResources = ref([])
const bookmarksLoading = ref(false)
const bookmarkArticlesLoading = ref(false)
const bookmarkResourcesLoading = ref(false)
const bookmarkTab = ref('problems') // problems | articles | resources
const editingIntro = ref(false)

const problemLists = ref([])
const listLoading = ref(false)
const showListDialog = ref(false)
const editingListId = ref(null)
const listForm = ref({ name: '', description: '', isPublic: false })
const viewingListId = ref(null)
const viewingProblems = ref([])
const viewingLoading = ref(false)

const followingList = ref([])
const followingLoading = ref(false)
const followerList = ref([])
const followerLoading = ref(false)

// F73: 参赛记录
const contestHistory = ref([])
const contestHistoryLoading = ref(false)

// F12: API Key
const apiKeyCopied = ref(false)
const regeneratingApiKey = ref(false)
const apiKeyDisplay = computed(() => profile.value.apiKey || '暂无，点击"重新生成"创建')
async function copyApiKey() {
  if (!profile.value.apiKey) return
  try {
    await navigator.clipboard.writeText(profile.value.apiKey)
    apiKeyCopied.value = true
    setTimeout(() => { apiKeyCopied.value = false }, 2000)
  } catch { ElMessage.warning('复制失败，请手动复制') }
}
async function handleRegenerateApiKey() {
  try {
    await ElMessageBox.confirm('重新生成后，旧的 API Key 将立即失效，确认继续？', '确认重新生成', { type: 'warning' })
  } catch { return }
  regeneratingApiKey.value = true
  try {
    const res = await api.post('/profile/api-key/regenerate')
    if (res?.code === 200) {
      profile.value.apiKey = res.apiKey
      ElMessage.success('API Key 已重新生成')
    } else {
      ElMessage.error(res?.message || '操作失败')
    }
  } catch (e) { ElMessage.error('操作失败') }
  regeneratingApiKey.value = false
}
const contestChartRef = ref(null)
let contestChart = null

const contestBestRank = computed(() => {
  const ranks = contestHistory.value.filter(c => c.rank > 0).map(c => c.rank)
  return ranks.length > 0 ? Math.min(...ranks) : '-'
})

const contestTotalSolved = computed(() => {
  return contestHistory.value.reduce((sum, c) => sum + (c.solved || 0), 0)
})

const contestWinRate = computed(() => {
  if (contestHistory.value.length === 0) return 0
  const top30 = contestHistory.value.filter(c => c.rank > 0 && c.totalParticipants > 0 && c.rank <= Math.ceil(c.totalParticipants * 0.3))
  return Math.round((top30.length / contestHistory.value.length) * 100)
})

function formatPenalty(p) {
  if (p == null || p === 0) return '-'
  const h = Math.floor(p / 60)
  const m = p % 60
  return h > 0 ? `${h}:${String(m).padStart(2, '0')}` : `${m}m`
}

async function fetchContestHistory() {
  contestHistoryLoading.value = true
  try {
    contestHistory.value = await getContestHistory(userId.value) || []
  } catch (e) { console.error('获取参赛记录失败:', e) }
  finally {
    contestHistoryLoading.value = false
    await nextTick()
    renderContestChart()
  }
}

function renderContestChart() {
  if (!contestChartRef.value || contestHistory.value.length === 0) return
  if (contestChart) contestChart.dispose()
  contestChart = echarts.init(contestChartRef.value)

  // 按时间正序排列
  const sorted = [...contestHistory.value].sort((a, b) => {
    return (a.startTime || '').localeCompare(b.startTime || '')
  })

  const names = sorted.map(c => {
    const t = c.contestTitle || ''
    return t.length > 12 ? t.substring(0, 12) + '...' : t
  })
  const ranks = sorted.map(c => c.rank > 0 ? c.rank : null)
  const solved = sorted.map(c => c.solved || 0)

  contestChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['排名', '解题数'], bottom: 0 },
    grid: { left: 40, right: 40, top: 20, bottom: 30 },
    xAxis: { type: 'category', data: names, axisLabel: { rotate: 30, fontSize: 11 } },
    yAxis: [
      { type: 'value', name: '排名', inverse: true, min: 1, axisLabel: { fontSize: 11 } },
      { type: 'value', name: '解题数', axisLabel: { fontSize: 11 } }
    ],
    series: [
      {
        name: '排名', type: 'line', data: ranks, yAxisIndex: 0,
        lineStyle: { color: '#409eff' }, itemStyle: { color: '#409eff' },
        markLine: { silent: true, data: [{ type: 'average', name: '平均排名' }] }
      },
      {
        name: '解题数', type: 'bar', data: solved, yAxisIndex: 1,
        itemStyle: { color: '#67c23a' }
      }
    ]
  })
}

const userId = computed(() => Number(userStore.userId))

async function handleDragEnd(listId, evt) {
  const orderedIds = viewingProblems.value.map(p => p.itemId)
  try { await reorderList(listId, orderedIds) } catch (e) { console.error('题单拖拽排序失败:', e) }
}

async function fetchProblemLists() {
  listLoading.value = true
  try { problemLists.value = await myLists(userId.value) || [] } catch (e) { console.error('获取题单列表失败:', e) }
  finally { listLoading.value = false }
}

function openNewListDialog() {
  editingListId.value = null
  listForm.value = { name: '', description: '', isPublic: false }
  showListDialog.value = true
}

function openEditListDialog(list) {
  editingListId.value = list.id
  listForm.value = { name: list.name, description: list.description || '', isPublic: list.isPublic }
  showListDialog.value = true
}

async function handleSaveList() {
  if (!listForm.value.name.trim()) { ElMessage.warning('请输入题单名称'); return }
  try {
    if (editingListId.value) {
      await updateList(editingListId.value, { userId: userId.value, ...listForm.value })
      ElMessage.success('题单已更新')
    } else {
      await createList({ userId: userId.value, ...listForm.value })
      ElMessage.success('题单已创建')
    }
    showListDialog.value = false
    await fetchProblemLists()
  } catch (e) { console.error('保存题单失败:', e) }
}

async function handleDeleteList(id) {
  try {
    await ElMessageBox.confirm('确定删除该题单？题目将从题单中移除。', '确认删除', { type: 'warning' })
    await deleteList(id, userId.value)
    ElMessage.success('题单已删除')
    if (viewingListId.value === id) { viewingListId.value = null; viewingProblems.value = [] }
    await fetchProblemLists()
  } catch (e) { console.error('删除题单失败:', e) }
}

async function viewListDetail(id) {
  if (viewingListId.value === id) { viewingListId.value = null; viewingProblems.value = []; return }
  viewingListId.value = id
  viewingLoading.value = true
  try {
    const res = await getListDetail(id, userId.value)
    viewingProblems.value = res.problems || []
  } catch (e) { console.error('获取题单详情失败:', e) }
  finally { viewingLoading.value = false }
}

async function handleRemoveProblem(listId, problemId) {
  try {
    await removeProblem(listId, problemId)
    viewingProblems.value = viewingProblems.value.filter(p => p.problemId !== problemId)
    ElMessage.success('已移除')
    await fetchProblemLists()
  } catch (e) { console.error('移除题目失败:', e) }
}

const showAddProblemDialog = ref(false)
const addToListId = ref(null)
const allProblems = ref([])
const problemSearch = ref('')
const addingProblemId = ref(null)

const filteredProblems = computed(() => {
  if (!problemSearch.value.trim()) return allProblems.value
  const kw = problemSearch.value.toLowerCase()
  return allProblems.value.filter(p =>
    p.title.toLowerCase().includes(kw) ||
    String(p.id).includes(kw) ||
    (p.tags || '').toLowerCase().includes(kw)
  )
})

async function openAddProblemDialog(listId) {
  addToListId.value = listId
  problemSearch.value = ''
  showAddProblemDialog.value = true
  if (allProblems.value.length === 0) {
    try { const res = await listProblems(); allProblems.value = res?.problems || [] } catch (e) { console.error('搜索题目失败:', e) }
  }
}

async function handleAddToList(problemId) {
  addingProblemId.value = problemId
  try {
    await addProblem(addToListId.value, problemId)
    ElMessage.success('已加入题单')
    if (viewingListId.value === addToListId.value) {
      await viewListDetail(addToListId.value)
    }
    await fetchProblemLists()
  } catch (e) { console.error('加入题目失败:', e) }
  addingProblemId.value = null
}

async function fetchUserArticles() {
  articlesLoading.value = true
  try {
    const res = await api.get('/article/my', { params: { userId: userId.value, page: articlePage.value, size: 10, status: articleTab.value } })
    const data = res?.data || res
    userArticles.value = data?.articles || data || []
    articleTotal.value = data?.total || 0
    articlePages.value = data?.pages || 0
  } catch (e) { console.error('获取文章列表失败:', e) }
  finally { articlesLoading.value = false }
}

function formatTime(t) { return t ? new Date(t).toLocaleString('zh-CN') : '-' }
function typeLabel(t) { return { GENERAL: '综合', QUESTION: '求助', SHARE: '题解', SOLUTION: '题解' }[t] || t }
function langLabel(l) { return { java: 'Java', cpp: 'C++', c: 'C', python: 'Python', go: 'Go' }[l] || l || '-' }
function diffType(d) { return { EASY: 'success', MEDIUM: 'warning', HARD: 'danger' }[d] || 'info' }

async function fetchFollowing() {
  followingLoading.value = true
  try { followingList.value = await getFollowing(userId.value) || [] } catch (e) { console.error('获取关注列表失败:', e) }
  followingLoading.value = false
}

async function fetchFollowers() {
  followerLoading.value = true
  try { followerList.value = await getFollowers(userId.value) || [] } catch (e) { console.error('获取粉丝列表失败:', e) }
  followerLoading.value = false
}

async function handleUnfollow(targetUserId) {
  try {
    await toggleFollow(targetUserId)
    ElMessage.success('已取消关注')
    await Promise.all([fetchFollowing(), fetchFollowers()])
  } catch (e) { console.error('取消关注失败:', e) }
}

function onTabChange(key) {
  router.replace({ query: { tab: key } })
  if (key === 'posts') fetchUserPosts()
  if (key === 'bookmarks') fetchBookmarks()
  if (key === 'problemLists' && problemLists.value.length === 0) fetchProblemLists()
  if (key === 'following') fetchFollowing()
  if (key === 'followers') fetchFollowers()
  if (key === 'articles') fetchUserArticles()
  if (key === 'contests' && contestHistory.value.length === 0) fetchContestHistory()
}

watch(() => route.query.tab, (t) => {
  if (t && t !== activeTab.value) { activeTab.value = t; onTabChange(t) }
})

async function fetchUserPosts() {
  postsLoading.value = true
  try {
    const res = await listPosts({ authorId: userId.value, page: postPage.value, size: 10 })
    userPosts.value = res.posts || []
    postTotal.value = res.total || 0
    postPages.value = res.pages || 0
  } catch (e) { console.error('获取帖子列表失败:', e) }
  postsLoading.value = false
}

async function fetchBookmarks() {
  bookmarksLoading.value = true
  try {
    const res = await api.get('/bookmark/my', { params: { userId: userId.value } })
    const bookmarks = res || []
    if (bookmarks.length > 0) {
      const ids = bookmarks.map(b => b.problemId).join(',')
      bookmarkedProblems.value = await api.get('/problem/batch', { params: { ids } }) || []
    }
  } catch (e) { console.error('获取收藏列表失败:', e) }
  bookmarksLoading.value = false
}

async function fetchArticleBookmarks() {
  if (bookmarkedArticles.value.length > 0) return
  bookmarkArticlesLoading.value = true
  try {
    const res = await myArticleBookmarks(1, 100)
    bookmarkedArticles.value = res?.articles || res?.content || []
  } catch (e) { console.error('获取文章收藏失败:', e) }
  bookmarkArticlesLoading.value = false
}

async function fetchResourceBookmarks() {
  if (bookmarkedResources.value.length > 0) return
  bookmarkResourcesLoading.value = true
  try {
    const res = await myResourceBookmarks(1, 100)
    bookmarkedResources.value = res?.resources || res?.content || []
  } catch (e) { console.error('获取资料收藏失败:', e) }
  bookmarkResourcesLoading.value = false
}

function subStatusType(s) { const m = { AC: 'success', WA: 'danger', TLE: 'warning', MLE: 'warning', RE: 'danger', CE: '', PENDING: 'info' }; return m[s] || 'info' }

async function saveIntro() {
  updating.value = true
  try {
    const r = await updateProfile({ userId: userId.value, signature: editForm.value.signature })
    if (r && r.ok) {
      ElMessage.success('简介已更新')
      profile.value.signature = editForm.value.signature
      editingIntro.value = false
    } else { ElMessage.error(r?.msg || '更新失败') }
  } catch (e) { console.error('更新简介失败:', e) }
  updating.value = false
}

async function handleUpdate() {
  updating.value = true
  try {
    const { signature, skills, ...fields } = editForm.value
    // 过滤空值，避免空生日等导致后端日期解析失败
    const cleanFields = Object.fromEntries(
      Object.entries(fields).filter(([, v]) => v !== '' && v !== null && v !== undefined)
    )
    const r = await updateProfile({ userId: userId.value, ...cleanFields, skills: skillList.value.join(',') })
    if (r && r.ok) {
      ElMessage.success('资料已更新')
      profile.value = await getProfile(userId.value)
      const newSkills = profile.value.skills || ''
      skillList.value = newSkills ? newSkills.split(',').map(s => s.trim()).filter(Boolean) : []
      editForm.value = {
        gender: profile.value.gender || '',
        nationality: profile.value.nationality || '',
        teamGroup: profile.value.teamGroup || '',
        birthday: profile.value.birthday || '',
        signature: profile.value.signature || '',
        skills: profile.value.skills || '',
        githubUrl: profile.value.githubUrl || '',
        codeforcesHandle: profile.value.codeforcesHandle || ''
      }
    } else { ElMessage.error(r?.msg || '更新失败') }
  } catch (e) { console.error('更新资料失败:', e) }
  updating.value = false
}

async function handleChangePwd() {
  if (!pwdForm.value.oldPassword || !pwdForm.value.newPassword) { ElMessage.warning('请填写完整'); return }
  changingPwd.value = true
  try { const r = await changePassword({ userId: userId.value, oldPassword: pwdForm.value.oldPassword, newPassword: pwdForm.value.newPassword }); if (r && r.ok) { ElMessage.success('密码已修改'); pwdForm.value = { oldPassword: '', newPassword: '' } } else { ElMessage.error(r?.msg || '修改失败') } } catch (e) { console.error('修改密码失败:', e) }
  changingPwd.value = false
}

function beforeAvatarUpload(file) {
  const isImage = file.type.startsWith('image/')
  const isLt2M = file.size / 1024 / 1024 < 2
  if (!isImage) { ElMessage.error('只能上传图片'); return false }
  if (!isLt2M) { ElMessage.error('图片大小不超过2MB'); return false }
  return true
}

async function handleAvatarUpload({ file }) {
  try {
    const formData = new FormData()
    formData.append('file', file)
    formData.append('userId', userId.value)
    const res = await api.post('/profile/avatar', formData, { headers: { 'Content-Type': 'multipart/form-data' } })
    if (res?.code === 200) {
      profile.value.avatar = res.avatar
      ElMessage.success('头像更新成功')
    }
  } catch (e) { ElMessage.error('上传失败') }
}

async function fetchSubmissions() {
  subsLoading.value = true
  try {
    const res = await getMySubmissionsPaged(subPage.value, 20)
    recentSubmissions.value = res.submissions || []
    subTotal.value = res.total || 0
    subPages.value = res.pages || 0
  } catch (e) { console.error('获取提交记录失败:', e) }
  subsLoading.value = false
}

onMounted(async () => {
  try {
    profile.value = await getProfile(userId.value); history.value = await getHistory()
    await fetchSubmissions()
    const skills = profile.value.skills || ''
    skillList.value = skills ? skills.split(',').map(s => s.trim()).filter(Boolean) : []
    editForm.value = { gender: profile.value.gender || '', nationality: profile.value.nationality || '', teamGroup: profile.value.teamGroup || '', birthday: profile.value.birthday || '', signature: profile.value.signature || '', skills: skills, githubUrl: profile.value.githubUrl || '', codeforcesHandle: profile.value.codeforcesHandle || '' }
  } catch (e) { console.error('加载个人信息失败:', e) }
  loading.value = false

  // 恢复页面刷新前的 tab 状态
  if (activeTab.value === 'articles') fetchUserArticles()
  if (activeTab.value === 'bookmarks') fetchBookmarks()
  if (activeTab.value === 'problemLists') fetchProblemLists()
  if (activeTab.value === 'following') fetchFollowing()
  if (activeTab.value === 'followers') fetchFollowers()
  if (activeTab.value === 'contests') fetchContestHistory()
  if (activeTab.value === 'posts') fetchUserPosts()
})

onBeforeUnmount(() => {
  if (contestChart) { contestChart.dispose(); contestChart = null }
})
</script>

<style scoped>
.profile-layout { display: grid; grid-template-columns: 260px 1fr; gap: var(--spacing-gap); }
.profile-left, .profile-main { min-width: 0; }
.admin-badge { position: absolute; top: 10px; left: 10px; }
.online-status { display: flex; align-items: center; justify-content: center; gap: 4px; font-size: 12px; color: var(--color-muted); margin: 4px 0; }
.online-dot { width: 8px; height: 8px; border-radius: 50%; background: #9ca3af; flex-shrink: 0; }
.online-status.online .online-dot { background: #22c55e; }
.online-status.online { color: #22c55e; }
.info-list { margin-top: 8px; }
.info-row { display: flex; justify-content: space-between; padding: 6px 0; font-size: 13px; border-bottom: 1px solid var(--color-border); }
.info-row span:first-child { color: var(--color-muted); }
.nav-links { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.nav-link-card { border: none; background: none; padding: 8px 14px; cursor: pointer; color: var(--color-text-secondary); font-size: 13px; font-weight: 500; transition: all var(--duration-fast); position: relative; font-family: inherit; white-space: nowrap; }
.nav-link-card:hover { color: var(--color-accent); }
.nav-link-card.active { color: var(--color-accent); }
.nav-link-card.active::after { content: ''; position: absolute; bottom: -1px; left: 8px; right: 8px; height: 2px; background: var(--color-accent); border-radius: 1px; }
.post-card-item { padding: 14px 16px; cursor: pointer; transition: all var(--duration-fast); border-left: 3px solid transparent; }
.post-card-item:hover { box-shadow: var(--shadow-hover); border-left-color: var(--color-accent); }
.post-card-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 6px; }
.pp-type { font-size: 10px; font-weight: 600; padding: 2px 8px; border-radius: 3px; background: var(--color-bg); color: var(--color-muted); }
.pp-type.QUESTION { background: #fef3c7; color: #b45309; }
.pp-type.SHARE { background: #d1fae5; color: #065f46; }
.pp-type.SOLUTION { background: #dbeafe; color: #1e40af; }
.post-card-title { font-size: 14px; font-weight: 600; color: var(--color-text); margin-bottom: 4px; }
.post-card-time { font-size: 11px; color: var(--color-muted); }
.post-card-meta { font-size: 12px; color: var(--color-muted); }
.empty-state { text-align: center; padding: 32px; color: var(--color-muted); }
.pagination-bar { display: flex; justify-content: center; }

.bookmark-subnav { display: flex; gap: 0; border-bottom: 2px solid var(--color-border); margin-bottom: 16px; }
.bookmark-subnav-item { padding: 8px 20px; cursor: pointer; font-size: 14px; color: var(--color-muted); border-bottom: 2px solid transparent; margin-bottom: -2px; transition: all 0.2s; }
.bookmark-subnav-item:hover { color: var(--color-primary); }
.bookmark-subnav-item.active { color: var(--color-primary); border-bottom-color: var(--color-primary); font-weight: 600; }
.heatmap-legend { display: flex; align-items: center; justify-content: flex-end; gap: 4px; margin-top: 8px; font-size: 11px; color: var(--color-muted); }
.legend-swatch { width: 12px; height: 12px; border-radius: 0; }
.intro-body { font-size: 14px; line-height: 1.8; padding: 8px 0; }
.intro-body::-webkit-scrollbar { width: 4px; }
.drag-handle { font-size: 16px; color: var(--color-muted); cursor: grab; letter-spacing: -2px; user-select: none; }
.drag-handle:active { cursor: grabbing; }
.pl-table-header { display: flex; align-items: center; padding: 8px 12px; border-bottom: 2px solid var(--color-border); font-size: 12px; font-weight: 600; color: var(--color-muted); }
.pl-row { display: flex; align-items: center; padding: 8px 12px; border-bottom: 1px solid var(--color-border); transition: background var(--duration-fast); }
.pl-row:hover { background: var(--color-bg); }
.pl-col-drag { width: 50px; flex-shrink: 0; }
.pl-col-title { flex: 1; min-width: 0; font-size: 14px; }
.pl-col-diff { width: 80px; flex-shrink: 0; text-align: center; }
.pl-col-op { width: 70px; flex-shrink: 0; text-align: right; }
.loading-list { padding: 8px 0; }
.follow-row { display: flex; align-items: center; gap: 12px; padding: 10px 12px; border-bottom: 1px solid var(--color-border-light); cursor: pointer; transition: background var(--duration-fast); }
.follow-row:hover { background: var(--color-bg); }
.follow-name { flex: 1; font-size: 14px; font-weight: 500; }
.follow-time { font-size: 12px; color: var(--color-muted); }
.skills-tags { display: flex; flex-wrap: wrap; gap: 4px; margin-bottom: 4px; }

/* F73: 参赛记录统计卡片 */
.stat-card {
  flex: 1; min-width: 100px;
  text-align: center; padding: 14px 10px;
  background: var(--color-bg); border-radius: 8px;
  border: 1px solid var(--color-border);
}
.stat-num { font-size: 22px; font-weight: 700; color: var(--color-accent); }
.stat-label { font-size: 12px; color: var(--color-muted); margin-top: 4px; }
.profile-link { color: var(--color-accent); font-size: 12px; word-break: break-all; }
.profile-link:hover { text-decoration: underline; }
</style>
