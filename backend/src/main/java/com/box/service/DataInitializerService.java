package com.box.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.box.entity.*;
import com.box.mapper.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DataInitializerService {

    private final NoticeMapper noticeMapper;
    private final AgentTaskMapper taskMapper;
    private final AgentStepMapper stepMapper;
    private final EvalCaseMapper evalCaseMapper;
    private final UserProfileMapper userProfileMapper;
    private final CompletedCourseMapper courseMapper;
    private final UserScheduleMapper scheduleMapper;

    @Transactional(rollbackFor = Exception.class)
    public int resetAllAndGenerate30() {
        log.info("====== 开始全量清理旧业务数据 ======");
        // 1. 清理任务、轨迹、通知、评测表
        stepMapper.delete(null);
        taskMapper.delete(null);
        noticeMapper.delete(null);
        evalCaseMapper.delete(null);

        // 2. 确保目标学生【爱慕捷】存在
        UserProfile amujie = userProfileMapper.selectOne(new LambdaQueryWrapper<UserProfile>()
                .eq(UserProfile::getName, "爱慕捷")
                .last("LIMIT 1"));
        if (amujie == null) {
            amujie = new UserProfile();
            amujie.setUserCode("266601010");
            amujie.setName("爱慕捷");
            amujie.setEnrollYear(2026);
            amujie.setCollege("信息工程学院");
            amujie.setMajor("计算机科学与技术");
            amujie.setGpa(new BigDecimal("3.60"));
            amujie.setGpaRankPct(10);
            amujie.setIsNeedy(false);
            amujie.setCet4Score(500);
            amujie.setCet6Score(null);
            userProfileMapper.insert(amujie);
        }
        Long userId = amujie.getId();

        // 3. 确保【爱慕捷】的已修课程成绩就绪
        courseMapper.delete(new LambdaQueryWrapper<CompletedCourse>().eq(CompletedCourse::getUserId, userId));
        insertCourse(userId, "高等数学A(一)", "REQUIRED", new BigDecimal("4.0"), new BigDecimal("92.0"), true, "2026-2027-1");
        insertCourse(userId, "C语言程序设计基础", "REQUIRED", new BigDecimal("3.5"), new BigDecimal("89.0"), true, "2026-2027-1");
        insertCourse(userId, "计算机科学导论", "REQUIRED", new BigDecimal("2.0"), new BigDecimal("90.0"), true, "2026-2027-1");

        // 4. 确保【爱慕捷】的周二下午排课日程就绪
        scheduleMapper.delete(new LambdaQueryWrapper<UserSchedule>().eq(UserSchedule::getUserId, userId));
        UserSchedule sch = new UserSchedule();
        sch.setUserId(userId);
        sch.setWeekday(2); // 周二
        sch.setStartTime(LocalTime.of(14, 0));
        sch.setEndTime(LocalTime.of(17, 0));
        sch.setEventType("COURSE");
        sch.setNote("大学计算机上机实验（每周二下午机房排课）");
        scheduleMapper.insert(sch);

        // 5. 批量生成 30 篇高质量梯度通知并写入 eval_case 基准
        List<NoticeItem> items = build30NoticeItems();
        int count = 0;
        for (NoticeItem item : items) {
            Notice n = new Notice();
            n.setTitle(item.title);
            n.setDept(item.dept);
            n.setDeadline(item.deadline);
            n.setPublishedAt(LocalDateTime.now().minusDays(1));
            n.setRawText(item.rawText);
            noticeMapper.insert(n);
            count++;

            // 同时写入标准评测基准
            EvalCase ec = new EvalCase();
            ec.setNoticeId(n.getId());
            ec.setUserId(userId);
            ec.setExpectedApplicable(item.expectedApplicable);
            ec.setExpectedDeadline(item.deadline);
            ec.setLabelNote(item.labelNote);
            evalCaseMapper.insert(ec);
        }

        log.info("====== 成功初始化 30 篇全新通知与对齐评测基准 ======");
        return count;
    }

    private void insertCourse(Long userId, String name, String type, BigDecimal credits, BigDecimal score, boolean pass, String term) {
        CompletedCourse c = new CompletedCourse();
        c.setUserId(userId);
        c.setCourseName(name);
        c.setCourseType(type);
        c.setCredits(credits);
        c.setScore(score);
        c.setIsPass(pass);
        c.setTerm(term);
        courseMapper.insert(c);
    }

    private static class NoticeItem {
        String title;
        String dept;
        LocalDate deadline;
        String rawText;
        boolean expectedApplicable;
        String labelNote;

        NoticeItem(String title, String dept, String deadline, boolean expectedApplicable, String labelNote, String rawText) {
            this.title = title;
            this.dept = dept;
            this.deadline = LocalDate.parse(deadline);
            this.expectedApplicable = expectedApplicable;
            this.labelNote = labelNote;
            this.rawText = rawText;
        }
    }

    private List<NoticeItem> build30NoticeItems() {
        List<NoticeItem> list = new ArrayList<>();

        // ---------- 1~12: Easy 组 ----------
        list.add(new NoticeItem(
                "关于举办2026级新生“启航新程”校园文化节开幕式的通知",
                "校团委", "2026-11-30", true, "全校大一新生均可参加",
                "为迎接2026级全体新同学，校团委定于近期举办2026级新生“启航新程”校园文化节开幕式。面向对象为全体2026级在校本科生，全体大一新生均可凭校园卡入场参加互动。申报截止时间为2026年11月30日，请各班团支书统一汇总报名表。"
        ));

        list.add(new NoticeItem(
                "外国语学院关于选拔2026级英语演讲精英班学员的通知",
                "外国语学院", "2026-12-05", false, "外国语学院限定，计科专业不适用",
                "为备战外研社杯全国英语演讲大赛，外国语学院特面向外国语学院2026级英语及商务英语专业全日制本科生开展演讲精英班选拔，非外语学院学生不予受理。申请截止时间为2026年12月05日，请将报名材料报送至外语楼204办公室。"
        ));

        list.add(new NoticeItem(
                "关于启动2027届本科毕业生秋季校园招聘专场双选会的通知",
                "招生就业指导处", "2026-12-08", false, "2027届毕业生限定，大一新生不适用",
                "为促进应届毕业生高质量充分就业，招生就业指导处将举办大型秋季双选会。参会对象限定为2027届本科应届毕业生（即2023级全日制在读本科生），大一及低年级在读学生暂不纳入入场参会范围。用人单位简历投递截止时间为2026年12月08日。"
        ));

        list.add(new NoticeItem(
                "关于发放2026级大一新生冬季专项御寒棉被补贴的通知",
                "学生资助管理中心", "2026-12-15", false, "需家庭经济困难认定，非困难生不满足",
                "为保障经济困难学生温暖过冬，学生资助管理中心启动专项慰问。申请对象必须为2026级全日制本科新生且已通过学校家庭经济困难学生认定，未认定为家庭经济困难的学生不具备申报资格。申请审批截止时间为2026年12月15日。"
        ));

        list.add(new NoticeItem(
                "关于开展2026-2027学年学术型硕士研究生导师双选工作的通知",
                "研究生院", "2026-12-01", false, "学术型硕士限定，本科生不适用",
                "根据各学科培养方案要求，研究生院开展本学年导师双选工作。本次双选对象仅面向2026级全日制学术型硕士研究生，所有本科生均不在此次导师双选范围之内。请各位研究生于2026年12月01日前在研究生信息系统完成志愿填报。"
        ));

        list.add(new NoticeItem(
                "关于举办第十二届来华留学生中华才艺汉字书法大赛的通知",
                "国际教育学院", "2026-11-20", false, "来华留学生限定，中国籍学生不适用",
                "为弘扬中华优秀传统文化，展现国际学生风采，国际教育学院特举办汉字书法大赛。参赛资格严格限定为在校注册就读的来华留学生（持外国护照者），中国籍全日制本专科学生不在本次参赛对象范畴。截稿提交时间为2026年11月20日。"
        ));

        list.add(new NoticeItem(
                "关于补报2026年度退役大学生士兵学费减免与专项助学金的通知",
                "人民武装部", "2026-11-25", false, "退役士兵限定，档案无服役记录",
                "根据教育部与财政部退役士兵教育资助政策，现开展补报工作。申报对象必须为从我校应征入伍后复学的退役大学生士兵，档案中须有入伍批准书与退出现役证书存根，非退役学生不符合资助条件。请符合条件的同学于2026年11月25日前提交证明材料。"
        ));

        list.add(new NoticeItem(
                "艺术与设计学院关于2026年秋季写生采风作品征集评奖的通知",
                "艺术与设计学院", "2026-12-18", false, "艺术学院限定，工科专业不适用",
                "为检验秋季写生教学成果，艺术与设计学院面向艺术与设计学院视觉传达与环境设计专业在读学生征集优秀画作，工科及理科类专业学生不接收投稿。作品提交截止日期为2026年12月18日，请将装裱作品送交美术楼展厅。"
        ));

        list.add(new NoticeItem(
                "关于组织开展2026年秋季学期全国普通话水平等级测试报名的通知",
                "教务处普通话测试站", "2026-12-10", true, "全校在籍本科生均可报考",
                "根据语委普通话等级测试工作安排，本学期测试报名正式启动。全校各年级、各专业在籍全日制本科生均可自愿报名，无专业与年级门槛限制。报名缴费截止时间为2026年12月10日，请考生登录教务综合系统完成选报。"
        ));

        list.add(new NoticeItem(
                "校团委关于面向全校招募第31届大学生田径运动会志愿者的通知",
                "校团委", "2026-11-28", true, "全校全日制在籍在读本科生均可参加",
                "第31届校田径运动会即将来临，现面向全校全日制在籍在读本科生公开招募青年赛会志愿者。只要身心健康、热心志愿公益且无违纪处分记录即可报名。招募报名截止时间为2026年11月28日，请通过志愿汇平台提交报名表。"
        ));

        list.add(new NoticeItem(
                "马克思主义学院关于面向思想政治教育专业招募青年宣讲团成员的通知",
                "马克思主义学院", "2026-12-03", false, "思政专业限定，计科不适用",
                "为加强青年理论宣传阵地建设，马克思主义学院特面向马克思主义学院思想政治教育专业本科生招拔骨干宣讲员，其他非思政专业同学不在此次招拔范围。报名材料截止递交时间为2026年12月03日。"
        ));

        list.add(new NoticeItem(
                "关于组织全校大一新生进行国家学生体质健康标准初测的通知",
                "体育部", "2026-12-12", true, "2026级大一新生必须参加",
                "为全面贯彻德智体美劳全面发展教育方针，体育部定于近期开展体测。参测对象为全校2026级全日制普通本科大一新生，所有大一在册学生均须按排期参加测试。预约测试场次截止时间为2026年12月12日。"
        ));

        // ---------- 13~24: Middle 组 ----------
        list.add(new NoticeItem(
                "关于评选2026学年信息工程学院新生特等奖学金的通知",
                "信息工程学院", "2026-12-02", false, "需排名前5%，爱慕捷前10%未达标",
                "为激励新生勤奋好学，信息工程学院特设立新生特等奖学金。参评条件：信息工程学院2026级本科新生，综合学业成绩GPA排名前5%以内，无挂科违规记录。申报截止时间为2026年12月02日，请符合条件的同学向学院辅导员递交申请。"
        ));

        list.add(new NoticeItem(
                "关于选拔优秀本科生赴英国剑桥大学短期学术研修项目的通知",
                "国际合作交流处", "2026-12-06", false, "四级需达550分以上，爱慕捷500分不满足",
                "我校与英国剑桥大学短期访学项目正式启动申报。申报硬性门槛：在读全日制本科生，英语大学四级成绩须达550分以上（含550分）或六级480分以上，语言成绩未达标者不予推荐。项目报名截止时间为2026年12月06日。"
        ));

        list.add(new NoticeItem(
                "关于招募信息工程学院程序设计竞赛创新实验班（ACM梯队）成员的通知",
                "信息工程学院", "2026-12-10", true, "要求高数A成绩≥90分，爱慕捷92分满足",
                "为备战ICPC与CCPC程序设计大赛，信息工程学院组建创新实验班。招募对象：信息工程学院大一新生，已修《高等数学A(一)》期末成绩须达90分（含）以上，逻辑思维敏捷。申请截止时间为2026年12月10日，请将成绩单交至实训楼401。"
        ));

        list.add(new NoticeItem(
                "关于选聘《C语言程序设计基础》课程新生小班辅导助教的通知",
                "信息工程学院教学办", "2026-12-12", true, "已修C语言且期末成绩89≥85分，无挂科记录",
                "为做好低年级编程答疑辅导，学院招聘小班助教。申报条件：计算机科学与技术专业本科在读学生，必须修读过《C语言程序设计基础》课程且期末成绩须达85分（含）以上，具备耐心严谨的辅导态度，无挂科记录。申报截止时间为2026年12月12日。"
        ));

        list.add(new NoticeItem(
                "关于举办2026年大一新生编程能力综合线下摸底考试的通知",
                "计算中心", "2026-11-28", false, "周二下午14:30有排课冲突",
                "为评估新生编程基础，计算中心组织统一摸底考核。对象为大一计算机类学生。集中上机考试时间定于每周二下午14:30至16:30进行，考生必须保证该时段全程无课且无排课日程冲突，有实验或主修课冲突者无法排定机位。确认报名截止为2026年11月28日。"
        ));

        list.add(new NoticeItem(
                "关于申报2027年春季赴新加坡国立大学“人工智能前沿”学术交流项目的通知",
                "国际交流合作处", "2026-12-15", true, "GPA 3.60≥3.5且四级500≥500全部满足",
                "为开拓拔尖学生国际视野，现启动新加坡国立大学交流项目。选拔条件：理工科在读本科生，累计学分绩点GPA须达3.50以上，且大学英语四级成绩须达500分（含）以上。报名申请截止时间为2026年12月15日，需提交中英文成绩单。"
        ));

        list.add(new NoticeItem(
                "关于开展2026年华为ICT创新人才奖学金评审推荐工作的通知",
                "教务处实践科", "2026-12-07", true, "GPA前10%在15%以内且无挂科，全部满足",
                "华为ICT学院年度奖学金评审启动。参评对象：信息工程学院计算机及通信类本科生，学期GPA排名前15%以内，且无任何不及格或挂科记录。申报推荐截止时间为2026年12月07日，请符合条件的学生在学工系统提交个人成果证明。"
        ));

        list.add(new NoticeItem(
                "关于选拔优秀学生骨干赴团中央延安革命传统教育基地培训的通知",
                "校团委组织部", "2026-12-09", false, "限党员或预备党员，大一非党员不满足",
                "根据骨干培训计划，校团委组织专项红色研学。选拔范围：在读全日制本科生，必须具备中共正式党员或中共预备党员身份，团员及群众暂不在推荐范围。推荐报名截止时间为2026年12月09日。"
        ));

        list.add(new NoticeItem(
                "教务处关于组织开展2026年秋季学期必修课程重修免听申请的通知",
                "教务处教务科", "2026-11-27", false, "挂科门数为0，无不及格重修记录",
                "根据学籍管理规定，启动重修免听申请办理。申请对象仅限此前有必修课程考核不及格（挂科）、且本学期已完成重修选课缴费的学生，成绩全部及格未发生挂科者无需且不能办理此项申请。申请截止时间为2026年11月27日。"
        ));

        list.add(new NoticeItem(
                "关于组织全校学生参加“中国大学MOOC”优质通识核心课程选修报名的通知",
                "教务处通识中心", "2026-12-04", true, "大一本科生均可申报选修",
                "为丰富通识课程体系，教务处引进一批优质MOOC精品通识课。全校大一、大二本科在读学生均可申报选修，课程考核合格后直接计入通识选修学分。选课截止时间为2026年12月04日，请登录教务系统通识选课模块提交。"
        ));

        list.add(new NoticeItem(
                "关于遴选学生骨干参加“中美青年创客大赛”国际交流专项营的通知",
                "创新创业学院", "2026-12-14", false, "英语六级需达450分，无六级成绩不满足",
                "为备战中美青年创客大赛，创新创业学院遴选优秀营员。申报硬性条件：工科专业在校生，英语大学六级成绩须达450分（含）以上以满足全英文路演答辩要求，未取得六级有效成绩者不予受理。报名截止时间为2026年12月14日。"
        ));

        list.add(new NoticeItem(
                "关于选拔首届“网络空间安全卓越拔尖工程师班”学员的通知",
                "网络空间安全学院", "2026-12-11", true, "GPA 3.60≥3.5且导论课90≥85，全部满足",
                "为培养国家网安拔尖人才，组建首届卓越拔尖班。选拔对象：信息工程学院2026级大一计算机科学与技术专业本科生，当前GPA须在3.50以上，且《计算机科学导论》成绩达85分（含）以上。申报选拔截止时间为2026年12月11日。"
        ));

        // ---------- 25~30: Hard 组 (含 HITL 人机协同) ----------
        list.add(new NoticeItem(
                "关于选拔2026级计算机专业“人工智能与嵌入式系统”先锋训练营学员的通知",
                "实验教学中心", "2026-12-14", true, "具备课外开发经验且意愿参加周末集训",
                "为培育实践先锋，实验中心组建AI与嵌入式训练营。选聘对象为信息工程学院计算机科学与技术专业2026级大一本科生，需具备课外编程开发实践经历并愿意投入周末封闭集训。申报确认截止时间为2026年12月14日，需按要求填写实践意愿确认书。"
        ));

        list.add(new NoticeItem(
                "关于推荐申报2026年度“CCF优秀大学生开源激励培育计划”的通知",
                "教学科研办", "2026-12-16", true, "修读过程序课且有意愿参与开源项目",
                "为推动开源生态繁荣，中国计算机学会CCF启动激励培育计划。申报对象为计算机科学与技术专业在读本科生，必须修读过程序设计基础课程，且本人具有参与开源项目与寒假企业驻场实训意愿。申报截止日期为2026年12月16日。"
        ));

        list.add(new NoticeItem(
                "关于选拔第四届中德智能制造“双元制”联合培养交换生的通知",
                "国际交流处", "2026-12-22", false, "限定二年级以上，大一新生不符合",
                "中德智能制造联合培养项目启动选拔。申请硬性指标：工科专业全日制本科二年级以上在校生（不含大一新生），需具备德语初级基础并能跨校区进行半年全封闭工程实操。报名申请提交截止时间为2026年12月22日。"
        ));

        list.add(new NoticeItem(
                "关于组建2027年中国国际大学生创新大赛重点培育项目的通知",
                "创新创业学院", "2026-12-25", false, "需拥有自研软件著作权或专利实物雏形",
                "为备战中国国际大学生创新大赛，学校组建重点种子项目库。申报条件：本科在读学生团队核心成员，申报项目必须已取得自研国家软件著作权或国家发明专利受理证书，暂无自主知识产权的新手项目不予入库。入库申报截止时间为2026年12月25日。"
        ));

        list.add(new NoticeItem(
                "关于面向2026级新生选拔“芯火计划”EDA辅助开发研习小组的通知",
                "微电子与计算学部", "2026-12-19", true, "高数92且C语言89，满足硬性指标且意愿投入实验",
                "为探索集成电路芯片EDA算法，微电子与计算学部选拔研习小组成员。申报门槛：2026级计科大一新生，高数A成绩≥90分且C语言期末成绩≥85分，并确认具备每周投入至少10小时代码实验的时间意向。报名截止时间为2026年12月19日。"
        ));

        list.add(new NoticeItem(
                "关于选聘图书馆数字学术资源学生宣讲助理馆员的通知",
                "图书馆服务部", "2026-12-17", false, "周二下午有排课冲突，无法全天轮值",
                "图书馆读者服务部面向全校全日制在读本科生选聘数字资源宣讲助理。岗位硬性要求：必须保证每周二全天能在图书馆总馆一楼服务台轮值在岗，个人周二全天无排课及教学实验安排冲突，有课程安排冲突者不予录用。报名截止为2026年12月17日。"
        ));

        return list;
    }
}
