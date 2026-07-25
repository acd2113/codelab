package com.oj.ojcopilot;

import com.oj.ojcopilot.pojo.Admin;
import com.oj.ojcopilot.pojo.ArticleCategory;
import com.oj.ojcopilot.pojo.ResourceCategory;
import com.oj.ojcopilot.pojo.Tag;
import com.oj.ojcopilot.repository.AdminRepository;
import com.oj.ojcopilot.repository.ArticleCategoryRepository;
import com.oj.ojcopilot.repository.ResourceCategoryRepository;
import com.oj.ojcopilot.repository.TagRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.amqp.rabbit.annotation.EnableRabbit;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;

@SpringBootApplication(scanBasePackages = "com.oj.ojcopilot")
@EnableRabbit
@EnableCaching
// @EnableAsync 已迁移至 AppConfig（含线程池配置 + 异常处理器）
public class OjCopilotApplication {
    private static final Logger logger = LoggerFactory.getLogger(OjCopilotApplication.class);

    public static void main(String[] args) {
        SpringApplication.run(OjCopilotApplication.class, args);
    }

    @Bean
    CommandLineRunner initAdmin(AdminRepository adminRepository, PasswordEncoder passwordEncoder) {
        return args -> {
            Admin admin = adminRepository.findByAccount("admin");
            if (admin == null) {
                admin = new Admin();
                admin.setAccount("admin");
                // 生成随机12位初始密码，仅首次启动时打印到日志
                String defaultPassword = java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 12);
                admin.setPassword(passwordEncoder.encode(defaultPassword));
                adminRepository.save(admin);
                logger.info("============================================================");
                logger.info("Admin account created. Initial credentials:");
                logger.info("  account: admin");
                logger.info("  password: {}  <-- SAVE THIS, it will NOT be shown again", defaultPassword);
                logger.info("============================================================");
            }
        };
    }

    @Bean
    CommandLineRunner initFulltextIndex(JdbcTemplate jdbc) {
        return args -> {
            try {
                jdbc.execute("ALTER TABLE problem ADD FULLTEXT INDEX ft_problem (title, description, input_desc, output_desc, tags)");
                logger.info("FULLTEXT index ft_problem created.");
            } catch (Exception e) {
                // Index already exists or table not ready — ignore
            }
        };
    }

    @Bean
    CommandLineRunner initArticleCategories(ArticleCategoryRepository categoryRepository) {
        return args -> {
            if (categoryRepository.count() > 0) return;

            // 先保存一级分类（让数据库自动生成ID）
            ArticleCategory algo = saveCat(categoryRepository, "算法", 0, 1);
            ArticleCategory sys = saveCat(categoryRepository, "系统设计", 0, 2);
            ArticleCategory lang = saveCat(categoryRepository, "语言", 0, 3);
            ArticleCategory exp = saveCat(categoryRepository, "经验", 0, 4);
            ArticleCategory other = saveCat(categoryRepository, "其他", 0, 5);

            // 算法子类
            saveCat(categoryRepository, "动态规划", algo.getId(), 1);
            saveCat(categoryRepository, "贪心", algo.getId(), 2);
            saveCat(categoryRepository, "图论", algo.getId(), 3);
            saveCat(categoryRepository, "搜索", algo.getId(), 4);
            saveCat(categoryRepository, "字符串", algo.getId(), 5);
            saveCat(categoryRepository, "数学", algo.getId(), 6);
            saveCat(categoryRepository, "数据结构", algo.getId(), 7);
            saveCat(categoryRepository, "其他算法", algo.getId(), 8);

            // 系统设计子类
            saveCat(categoryRepository, "分布式", sys.getId(), 1);
            saveCat(categoryRepository, "数据库", sys.getId(), 2);
            saveCat(categoryRepository, "微服务", sys.getId(), 3);
            saveCat(categoryRepository, "高并发", sys.getId(), 4);
            saveCat(categoryRepository, "架构", sys.getId(), 5);
            saveCat(categoryRepository, "其他系统设计", sys.getId(), 6);

            // 语言子类
            saveCat(categoryRepository, "Java", lang.getId(), 1);
            saveCat(categoryRepository, "C++", lang.getId(), 2);
            saveCat(categoryRepository, "Python", lang.getId(), 3);
            saveCat(categoryRepository, "Go", lang.getId(), 4);
            saveCat(categoryRepository, "Rust", lang.getId(), 5);
            saveCat(categoryRepository, "JS/TS", lang.getId(), 6);
            saveCat(categoryRepository, "其他语言", lang.getId(), 7);

            // 经验子类
            saveCat(categoryRepository, "竞赛经验", exp.getId(), 1);
            saveCat(categoryRepository, "面试经验", exp.getId(), 2);
            saveCat(categoryRepository, "学习路线", exp.getId(), 3);
            saveCat(categoryRepository, "工具推荐", exp.getId(), 4);
            saveCat(categoryRepository, "其他经验", exp.getId(), 5);

            // 其他子类
            saveCat(categoryRepository, "杂谈", other.getId(), 1);
            saveCat(categoryRepository, "随笔", other.getId(), 2);

            logger.info("文章分类初始化完成：33条分类数据已插入");
        };
    }

    private ArticleCategory saveCat(ArticleCategoryRepository repo, String name, int parentId, int sortOrder) {
        ArticleCategory c = new ArticleCategory();
        c.setName(name);
        c.setParentId(parentId);
        c.setSortOrder(sortOrder);
        return repo.save(c);
    }

    @Bean
    CommandLineRunner initResourceCategories(ResourceCategoryRepository categoryRepository) {
        return args -> {
            if (categoryRepository.count() > 0) return;

            ResourceCategory tut = saveResCat(categoryRepository, "教程", 0, 1);
            ResourceCategory doc = saveResCat(categoryRepository, "文档", 0, 2);
            ResourceCategory tool = saveResCat(categoryRepository, "工具", 0, 3);
            ResourceCategory book = saveResCat(categoryRepository, "书籍", 0, 4);
            ResourceCategory video = saveResCat(categoryRepository, "视频", 0, 5);
            ResourceCategory other = saveResCat(categoryRepository, "其他", 0, 6);

            saveResCat(categoryRepository, "前端开发", tut.getId(), 1);
            saveResCat(categoryRepository, "后端开发", tut.getId(), 2);
            saveResCat(categoryRepository, "算法与数据结构", tut.getId(), 3);
            saveResCat(categoryRepository, "AI/机器学习", tut.getId(), 4);
            saveResCat(categoryRepository, "DevOps/运维", tut.getId(), 5);

            saveResCat(categoryRepository, "官方文档", doc.getId(), 1);
            saveResCat(categoryRepository, "API参考", doc.getId(), 2);
            saveResCat(categoryRepository, "速查表/CheatSheet", doc.getId(), 3);

            saveResCat(categoryRepository, "IDE/编辑器", tool.getId(), 1);
            saveResCat(categoryRepository, "调试工具", tool.getId(), 2);
            saveResCat(categoryRepository, "效率工具", tool.getId(), 3);
            saveResCat(categoryRepository, "UI/设计工具", tool.getId(), 4);

            saveResCat(categoryRepository, "编程语言", book.getId(), 1);
            saveResCat(categoryRepository, "系统设计", book.getId(), 2);
            saveResCat(categoryRepository, "计算机基础", book.getId(), 3);

            saveResCat(categoryRepository, "教程视频", video.getId(), 1);
            saveResCat(categoryRepository, "技术演讲/会议", video.getId(), 2);
            saveResCat(categoryRepository, "项目实战", video.getId(), 3);

            saveResCat(categoryRepository, "求职面试", other.getId(), 1);
            saveResCat(categoryRepository, "综合资源", other.getId(), 2);

            logger.info("资料文件夹初始化完成：28条数据已插入");
        };
    }

    private ResourceCategory saveResCat(ResourceCategoryRepository repo, String name, int parentId, int sortOrder) {
        ResourceCategory c = new ResourceCategory();
        c.setName(name); c.setParentId(parentId); c.setSortOrder(sortOrder);
        return repo.save(c);
    }

    @Bean
    CommandLineRunner initTags(TagRepository tagRepository) {
        return args -> {
            if (tagRepository.count() > 0) return;

            // 算法
            saveTag(tagRepository, "动态规划", "算法", "#3B82F6", "DP、状态转移、最优子结构");
            saveTag(tagRepository, "贪心", "算法", "#3B82F6", "贪心策略、局部最优");
            saveTag(tagRepository, "二分", "算法", "#3B82F6", "二分查找、二分答案");
            saveTag(tagRepository, "前缀和", "算法", "#3B82F6", "前缀和、差分数组");
            saveTag(tagRepository, "双指针", "算法", "#3B82F6", "双指针、滑动窗口");
            saveTag(tagRepository, "排序", "算法", "#3B82F6", "快速排序、归并排序、桶排序");
            saveTag(tagRepository, "递归", "算法", "#3B82F6", "递归、回溯、分治");
            saveTag(tagRepository, "BFS", "算法", "#3B82F6", "广度优先搜索");
            saveTag(tagRepository, "DFS", "算法", "#3B82F6", "深度优先搜索");
            saveTag(tagRepository, "状态压缩", "算法", "#3B82F6", "状态压缩DP、位运算优化");

            // 数据结构
            saveTag(tagRepository, "数组", "数据结构", "#10B981", "数组操作、遍历");
            saveTag(tagRepository, "链表", "数据结构", "#10B981", "单链表、双链表、快慢指针");
            saveTag(tagRepository, "栈", "数据结构", "#10B981", "栈、单调栈、表达式求值");
            saveTag(tagRepository, "队列", "数据结构", "#10B981", "队列、单调队列、优先队列");
            saveTag(tagRepository, "哈希表", "数据结构", "#10B981", "HashMap、HashSet、哈希映射");
            saveTag(tagRepository, "堆", "数据结构", "#10B981", "二叉堆、堆排序、TopK");
            saveTag(tagRepository, "树", "数据结构", "#10B981", "二叉树、BST、遍历");
            saveTag(tagRepository, "并查集", "数据结构", "#10B981", "Union-Find、连通分量");

            // 字符串
            saveTag(tagRepository, "字符串", "字符串", "#8B5CF6", "字符串操作、模式匹配");
            saveTag(tagRepository, "KMP", "字符串", "#8B5CF6", "KMP算法、前缀函数");
            saveTag(tagRepository, "Trie", "字符串", "#8B5CF6", "字典树、前缀树");

            // 图论
            saveTag(tagRepository, "图论", "图论", "#F59E0B", "图的遍历、拓扑排序");
            saveTag(tagRepository, "最短路", "图论", "#F59E0B", "Dijkstra、Floyd、Bellman-Ford");
            saveTag(tagRepository, "最小生成树", "图论", "#F59E0B", "Prim、Kruskal");

            // 数学
            saveTag(tagRepository, "数学", "数学", "#EF4444", "数学推导、公式");
            saveTag(tagRepository, "数论", "数学", "#EF4444", "质数、GCD、模运算");
            saveTag(tagRepository, "组合数学", "数学", "#EF4444", "排列组合、容斥原理");
            saveTag(tagRepository, "快速幂", "数学", "#EF4444", "快速幂、矩阵快速幂");

            // 竞赛
            saveTag(tagRepository, "模拟", "竞赛", "#06B6D4", "模拟题、实现题");
            saveTag(tagRepository, "枚举", "竞赛", "#06B6D4", "暴力枚举、剪枝");
            saveTag(tagRepository, "构造", "竞赛", "#06B6D4", "构造法");

            // 其他
            saveTag(tagRepository, "位运算", "其他", "#64748B", "位运算技巧");
            saveTag(tagRepository, "交互题", "其他", "#64748B", "交互式题目");

            logger.info("标签初始化完成：33个算法标签已插入");
        };
    }

    private void saveTag(TagRepository repo, String name, String category, String color, String description) {
        Tag t = new Tag();
        t.setName(name); t.setCategory(category); t.setColor(color); t.setDescription(description);
        repo.save(t);
    }

    @Bean
    RedisCacheConfiguration cacheConfiguration() {
        return RedisCacheConfiguration.defaultCacheConfig()
                .entryTtl(Duration.ofMinutes(5))
                .serializeValuesWith(RedisSerializationContext.SerializationPair.fromSerializer(RedisSerializer.json()));
    }
}
