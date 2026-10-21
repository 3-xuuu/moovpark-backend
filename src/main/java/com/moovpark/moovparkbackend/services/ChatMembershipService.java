package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
import com.moovpark.moovparkbackend.models.Student;
import com.moovpark.moovparkbackend.models.enums.OperatedBy;
import com.moovpark.moovparkbackend.models.enums.StaffRole;
import com.moovpark.moovparkbackend.models.enums.UserRole;
import com.moovpark.moovparkbackend.repositories.ClassRepository;
import com.moovpark.moovparkbackend.repositories.MessageRepository;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.PartnerRepository;
import com.moovpark.moovparkbackend.repositories.StaffRepository;
import com.moovpark.moovparkbackend.repositories.StudentClassRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.TeacherRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * ChatMembershipService — nguồn chân lý kiểm tra quyền vào mọi room chat NHÓM.
 *
 * <p>Dùng chung bởi {@code ChatController} (guard REST) và
 * {@code ChatChannelInterceptor} (guard WS subscribe/send) để không lệch logic.</p>
 *
 * <h3>Ba loại room nhóm</h3>
 * <ul>
 *   <li>{@code class_<classId>} — nhóm lớp. GV gửi, phụ huynh đọc.</li>
 *   <li>{@code dept_<partnerId>_<ROLE>} — kênh nội bộ một phòng ban. Staff cùng
 *       phòng ở node đó, cộng chủ trường. Ai cũng gửi được.</li>
 *   <li>{@code desk_<rootId>_<userId>} — hàng đợi "Nhà trường": một phụ huynh hoặc
 *       giáo viên nhắn tới trường, mọi lễ tân của trường nhìn thấy và trả lời.</li>
 *   <li>{@code hq_<nodeId>_<userId>} — hàng đợi hỗ trợ MoovPark: một nhân sự của
 *       trung tâm nhắn tới quản trị viên MoovPark.</li>
 * </ul>
 *
 * <p>WHY {@code hq_} neo theo TẪM NGƯỜI HỎI chứ không theo tenant: một luồng chung cho
 * cả cây tenant trộn câu hỏi của trụ sở với câu hỏi của từng chi nhánh vào một chỗ —
 * người hỏi đọc được việc của đơn vị khác, và admin không biết mình đang trả lời ai.
 * {@code nodeId} nằm sẵn trong tên room để inbox gọi đúng tên đơn vị mà không phải dò
 * lại hồ sơ người gửi.</p>
 *
 * <p>WHY {@code desk_} là room nhóm chứ không phải 1-1: phụ huynh không biết lễ tân
 * nào đang trực, và lễ tân nghỉ phép thì tin nhắn không được rơi vào hố đen. Hàng
 * đợi thuộc về TRƯỜNG, không thuộc về một nhân viên.</p>
 */
@Service
@RequiredArgsConstructor
public class ChatMembershipService {

    public static final String CLASS_ROOM_PREFIX = "class_";
    public static final String DEPT_ROOM_PREFIX = "dept_";
    public static final String DESK_ROOM_PREFIX = "desk_";
    public static final String HQ_ROOM_PREFIX = "hq_";

    /** Phòng ban trực hàng đợi "Nhà trường". */
    public static final StaffRole FRONT_DESK_ROLE = StaffRole.RECEPTION;

    private final TeacherRepository teacherRepository;
    private final ParentRepository parentRepository;
    private final ClassRepository classRepository;
    private final StudentRepository studentRepository;
    private final StudentClassRepository studentClassRepository;
    private final StaffRepository staffRepository;
    private final PartnerRepository partnerRepository;
    private final MessageRepository messageRepository;
    private final UserRepository userRepository;

    // ═══════════════════════ Nhận diện room ═══════════════════════

    public boolean isClassRoom(String room) {
        return room != null && room.startsWith(CLASS_ROOM_PREFIX);
    }

    public boolean isDeptRoom(String room) {
        return room != null && room.startsWith(DEPT_ROOM_PREFIX);
    }

    public boolean isDeskRoom(String room) {
        return room != null && room.startsWith(DESK_ROOM_PREFIX);
    }

    public boolean isHqRoom(String room) {
        return room != null && room.startsWith(HQ_ROOM_PREFIX);
    }

    /** Room nhóm lưu {@code messages.room_name} và {@code receiver_id = null}. Còn lại là 1-1. */
    public boolean isGroupRoom(String room) {
        return isClassRoom(room) || isDeptRoom(room) || isDeskRoom(room) || isHqRoom(room);
    }

    public static String deptRoom(Integer partnerId, StaffRole role) {
        return DEPT_ROOM_PREFIX + partnerId + "_" + role.name();
    }

    public static String deskRoom(Integer rootId, Integer userId) {
        return DESK_ROOM_PREFIX + rootId + "_" + userId;
    }

    public static String hqRoom(Integer nodeId, Integer userId) {
        return HQ_ROOM_PREFIX + nodeId + "_" + userId;
    }

    /** {@code hq_<nodeId>_<userId>}. Null nếu sai format. */
    public HqRoom parseHqRoom(String room) {
        if (!isHqRoom(room)) return null;
        String[] parts = room.split("_", 3);
        if (parts.length != 3) return null;
        try {
            return new HqRoom(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Parse classId từ room "class_<id>". Null nếu sai format. */
    public Integer parseClassId(String room) {
        if (!isClassRoom(room)) return null;
        try {
            return Integer.parseInt(room.substring(CLASS_ROOM_PREFIX.length()));
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
            return null;
        }
    }

    /** {@code dept_<partnerId>_<ROLE>}. Null nếu sai format hoặc role không tồn tại. */
    public DeptRoom parseDeptRoom(String room) {
        if (!isDeptRoom(room)) return null;
        String[] parts = room.split("_", 3);
        if (parts.length != 3) return null;
        try {
            return new DeptRoom(Integer.parseInt(parts[1]), StaffRole.valueOf(parts[2]));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** {@code desk_<rootId>_<userId>}. Null nếu sai format. */
    public DeskRoom parseDeskRoom(String room) {
        if (!isDeskRoom(room)) return null;
        String[] parts = room.split("_", 3);
        if (parts.length != 3) return null;
        try {
            return new DeskRoom(Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public record DeptRoom(Integer partnerId, StaffRole role) {}

    public record DeskRoom(Integer rootId, Integer askerUserId) {}

    public record HqRoom(Integer nodeId, Integer askerUserId) {}

    // ═══════════════════════ Quyền ═══════════════════════

    /**
     * Được ĐỌC / subscribe room nhóm này không.
     *
     * <p>Fail closed: room sai format, userId null, hoặc không phải room nhóm → false.
     * Người gọi phải tự xử lý room 1-1 (kiểm tra hai đầu trong tên room).</p>
     */
    public boolean isRoomMember(Integer userId, String room) {
        if (userId == null || room == null) return false;

        if (isClassRoom(room)) {
            Integer classId = parseClassId(room);
            return classId != null && isClassMember(userId, classId);
        }
        if (isDeptRoom(room)) {
            DeptRoom d = parseDeptRoom(room);
            return d != null && isDeptMember(userId, d);
        }
        if (isDeskRoom(room)) {
            DeskRoom d = parseDeskRoom(room);
            return d != null && isDeskMember(userId, d);
        }
        if (isHqRoom(room)) {
            HqRoom h = parseHqRoom(room);
            return h != null && isHqMember(userId, h);
        }
        return false;
    }

    /**
     * Được GỬI vào room nhóm này không.
     *
     * <p>Chỉ nhóm lớp mới bất đối xứng: GV gửi, phụ huynh đọc. Kênh phòng ban là hội
     * thoại nội bộ, hàng đợi lễ tân là hội thoại hai chiều — đọc được thì gửi được.</p>
     */
    public boolean canSendToRoom(Integer userId, String room) {
        if (isClassRoom(room)) {
            Integer classId = parseClassId(room);
            return classId != null && isClassTeacher(userId, classId);
        }
        return isRoomMember(userId, room);
    }

    /**
     * Staff đúng phòng ban ở đúng node, hoặc chủ sở hữu node đó.
     *
     * <p>Chủ trường vào được mọi kênh phòng ban của node mình: họ chịu trách nhiệm về
     * những gì nhân viên nói với nhau nhân danh trường.</p>
     */
    private boolean isDeptMember(Integer userId, DeptRoom room) {
        Optional<Staff> staff = staffRepository.findByUserId(userId);
        if (staff.isPresent()) {
            Staff s = staff.get();
            return room.partnerId().equals(s.getPartnerId()) && room.role() == s.getRole();
        }
        return ownsNodeOrChild(userId, room.partnerId());
    }

    /**
     * Người hỏi, HOẶC lễ tân / chủ của đơn vị phụ trách người hỏi, HOẶC chủ trường.
     *
     * <p>P4.5 (docs/ROLE_FUNCTION_MAP.md §11.7): hàng đợi xếp theo ĐVVH của người hỏi
     * ({@link #deskUnitsOf}). Trước đây mọi lễ tân trong cây thấy mọi phụ huynh — chi nhánh
     * nhượng quyền đọc được khách của chi nhánh khác.</p>
     * <ul>
     *   <li>Chủ root: mọi hàng đợi (trường chịu trách nhiệm cho hội thoại nhân danh nó).</li>
     *   <li>Lễ tân gắn root: người hỏi của root và của đơn vị trực thuộc — tin không chết vì
     *       chi nhánh không có lễ tân (chi nhánh đầu tiên của CENTER một cơ sở không có ai
     *       riêng, P4.7). Không thấy khách của đơn vị đối tác: đó là khách của công ty khác.</li>
     *   <li>Lễ tân / chủ của một chi nhánh, khu: chỉ người hỏi thuộc đơn vị đó.</li>
     * </ul>
     */
    private boolean isDeskMember(Integer userId, DeskRoom room) {
        if (userId.equals(room.askerUserId())) return true;

        Optional<Staff> staff = staffRepository.findByUserId(userId);
        if (staff.isPresent()) {
            Staff s = staff.get();
            return s.getRole() == FRONT_DESK_ROLE && nodeInRootScope(s.getPartnerId(), room.rootId())
                    && deskNodeServes(s.getPartnerId(), room);
        }
        Optional<Partner> owner = partnerRepository.findByUserId(userId);
        if (owner.isEmpty()) return false;
        Integer nodeId = owner.get().getId();
        if (nodeId.equals(room.rootId())) return true;
        return nodeInRootScope(nodeId, room.rootId()) && deskNodeServes(nodeId, room);
    }

    /** Lễ tân đứng ở {@code nodeId} có phụ trách người hỏi của {@code room} không (P4.5). */
    private boolean deskNodeServes(Integer nodeId, DeskRoom room) {
        return deskNodeServes(nodeId, room, deskUnitsOf(room.askerUserId(), room.rootId()));
    }

    /** Như trên, với ĐVVH của người hỏi đã tính sẵn (tránh tính lại cho mỗi node / mỗi room). */
    private boolean deskNodeServes(Integer nodeId, DeskRoom room, Set<Integer> units) {
        if (!nodeId.equals(room.rootId())) return units.contains(nodeId);
        return units.stream().anyMatch(unit -> unit.equals(room.rootId())
                || partnerRepository.findById(unit).map(p -> p.getOperatedBy() != OperatedBy.THIRD_PARTY).orElse(true));
    }

    /**
     * ĐVVH của người hỏi trong một trường — P4.5 (§11.3 luật 5): đơn vị nhà các con của phụ
     * huynh ({@code students.branch_id}). Khu tự vận hành quy về tổ hợp. Con chưa có đơn vị nhà,
     * hoặc người hỏi là giáo viên (pool của root) → root. Không bao giờ rỗng.
     */
    public Set<Integer> deskUnitsOf(Integer askerUserId, Integer rootId) {
        Set<Integer> units = new LinkedHashSet<>();
        Partner root = partnerRepository.findById(rootId).orElse(null);
        parentRepository.findByUserId(askerUserId).ifPresent(parent ->
                studentRepository.findByParentId(parent.getId()).forEach(student -> {
                    Integer home = student.getBranchId();
                    if (home == null || !rootId.equals(student.getRootTenantId())) return;
                    partnerRepository.findById(home).ifPresent(node -> units.add(
                            OperatingUnitService.isSelfOperatedZone(node, root) ? rootId : node.getId()));
                }));
        if (units.isEmpty()) units.add(rootId);
        return units;
    }

    /**
     * Bản batch của {@link #deskUnitsOf} cho nhiều room lễ tân: cùng luật, nhưng parents / students /
     * partners tra theo lô thay vì 3+ câu cho MỖI room (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1).
     */
    private Map<DeskRoom, Set<Integer>> deskUnitsOfAll(Collection<DeskRoom> rooms) {
        Map<DeskRoom, Set<Integer>> out = new java.util.HashMap<>();
        if (rooms.isEmpty()) return out;
        List<Integer> askers = rooms.stream().map(DeskRoom::askerUserId).filter(Objects::nonNull).distinct().toList();
        Map<Integer, Parent> parentByUser = new java.util.HashMap<>();
        if (!askers.isEmpty()) {
            for (Parent p : parentRepository.findByUserIdInOrderByIdAsc(askers)) parentByUser.putIfAbsent(p.getUserId(), p);
        }
        Map<Integer, List<Student>> studentsByParent = new java.util.HashMap<>();
        List<Integer> parentIds = parentByUser.values().stream().map(Parent::getId).toList();
        if (!parentIds.isEmpty()) {
            for (Student st : studentRepository.findByParentIdIn(parentIds)) {
                studentsByParent.computeIfAbsent(st.getParentId(), k -> new ArrayList<>()).add(st);
            }
        }
        Set<Integer> partnerIds = new LinkedHashSet<>();
        rooms.forEach(r -> { if (r.rootId() != null) partnerIds.add(r.rootId()); });
        studentsByParent.values().forEach(list -> list.forEach(st -> {
            if (st.getBranchId() != null) partnerIds.add(st.getBranchId());
        }));
        Map<Integer, Partner> partners = new java.util.HashMap<>();
        for (Partner p : partnerRepository.findAllById(partnerIds)) partners.put(p.getId(), p);

        for (DeskRoom room : rooms) {
            Integer rootId = room.rootId();
            Partner root = partners.get(rootId);
            Set<Integer> units = new LinkedHashSet<>();
            Parent parent = parentByUser.get(room.askerUserId());
            if (parent != null) {
                for (Student student : studentsByParent.getOrDefault(parent.getId(), List.of())) {
                    Integer home = student.getBranchId();
                    if (home == null || !rootId.equals(student.getRootTenantId())) continue;
                    Partner node = partners.get(home);
                    if (node != null) {
                        units.add(OperatingUnitService.isSelfOperatedZone(node, root) ? rootId : node.getId());
                    }
                }
            }
            if (units.isEmpty()) units.add(rootId);
            out.put(room, units);
        }
        return out;
    }

    /**
     * ChÍNH người hỏi, HOẶC quản trị viên MoovPark.
     *
     * <p>WHY chủ trung tâm KHÔNG đọc được luồng của nhân viên mình (khác
     * {@code desk_}, nơi chủ trường vào được mọi hàng đợi): {@code desk_} là hội
     * thoại NHÂN DANH trường với khách của họ, chủ trường chịu trách nhiệm về nó.
     * {@code hq_} thì ngược chiều — người của trung tâm hỏi nhà cung cấp, và câu
     * hỏi đó có thể là về chính cấp trên.</p>
     *
     * <p>Vẫn kiểm {@link #hqEligible} chứ không chỉ so userId: người mất hồ sơ
     * nhân sự (nghỉ việc) không được tiếp tục dùng kênh B2B của trung tâm cũ.</p>
     */
    public boolean isHqMember(Integer userId, HqRoom room) {
        if (userId == null || room == null) return false;
        if (userId.equals(room.askerUserId())) return hqEligible(userId);
        return isSystemAdmin(userId);
    }

    /**
     * Ai được mở kênh hỗ trợ: nhân sự của tenant (chủ CENTER/COMPLEX, chủ
     * PARTNER/ZONE con, staff).
     *
     * <p>WHY loại phụ huynh và giáo viên: kênh này là đường dây vận hành giữa trung
     * tâm và nhà cung cấp phần mềm. Khách hàng cuối hỏi trung tâm qua
     * {@code desk_}, không hỏi thẳng MoovPark — mở cho họ là biến hàng đợi B2B
     * thành hàng đợi B2C mà không ai bố trí người trực.</p>
     */
    public boolean hqEligible(Integer userId) {
        return hqNodeIdOf(userId) != null;
    }

    /**
     * Node mà người này đại diện khi nhắn cho MoovPark — chi nhánh của staff, hoặc
     * chính partner của chủ node. Null với phụ huynh / giáo viên.
     *
     * <p>Suy từ HỒ SƠ chứ không nhận từ client: nodeId nằm trong tên room nên nó quyết
     * định cả nhãn hiển thị lẫn {@code messages.partner_id} của mọi tin trong room.</p>
     */
    public Integer hqNodeIdOf(Integer userId) {
        if (userId == null) return null;

        Optional<Staff> staff = staffRepository.findByUserId(userId);
        if (staff.isPresent() && staff.get().getPartnerId() != null) return staff.get().getPartnerId();

        return partnerRepository.findByUserId(userId).map(Partner::getId).orElse(null);
    }

    /** Quản trị viên MoovPark — phía TRẢ LỜI mọi hàng đợi {@code hq_}. */
    public boolean isSystemAdmin(Integer userId) {
        if (userId == null) return false;
        return userRepository.findById(userId)
                .map(u -> u.getRoles() != null && u.getRoles().contains(UserRole.SYSTEM_ADMIN))
                .orElse(false);
    }

    /** {@code nodeId} chính là root, hoặc là chi nhánh con trực tiếp của root. */
    private boolean nodeInRootScope(Integer nodeId, Integer rootId) {
        if (nodeId == null || rootId == null) return false;
        if (rootId.equals(nodeId)) return true;
        return partnerRepository.findById(nodeId)
                .map(Partner::getParentId)
                .map(rootId::equals)
                .orElse(false);
    }

    /** Tài khoản Partner của caller sở hữu {@code nodeId}, hoặc nodeId là chi nhánh con của nó. */
    private boolean ownsNodeOrChild(Integer userId, Integer nodeId) {
        return partnerRepository.findByUserId(userId)
                .map(owner -> owner.getId().equals(nodeId) || nodeInRootScope(nodeId, owner.getId()))
                .orElse(false);
    }

    // ═══════════════════════ Nhóm lớp ═══════════════════════

    /**
     * GV của lớp HOẶC phụ huynh có con đang học trong lớp → được vào group.
     *
     * <p>WHY phụ huynh check qua CON (Student.parentId + student_classes) chứ
     * không qua bảng {@code parent_classes}: bảng đó không được code nào ghi
     * (luôn rỗng). Enrollment thực = student → student_classes.</p>
     */
    public boolean isClassMember(Integer userId, Integer classId) {
        if (userId == null || classId == null) return false;

        if (isClassTeacher(userId, classId)) return true;

        return parentRepository.findByUserId(userId)
                .map(p -> classIdsOfParent(p.getId()).contains(classId))
                .orElse(false);
    }

    /**
     * userId là GV phụ trách lớp classId.
     *
     * <p>WHY tách riêng: group chat lớp chỉ cho GV GỬI tin; phụ huynh chỉ ĐỌC.
     * Guard send (REST + WS) gọi method này; guard subscribe/đọc vẫn dùng
     * {@link #isClassMember} để phụ huynh xem được.</p>
     */
    public boolean isClassTeacher(Integer userId, Integer classId) {
        if (userId == null || classId == null) return false;
        return teacherRepository.findByUserId(userId)
                .flatMap(t -> classRepository.findById(classId)
                        .map(c -> c.getTeacherId() != null && c.getTeacherId().equals(t.getId())))
                .orElse(false);
    }

    /** ClassId các lớp con (đang học) của 1 phụ huynh — qua Student.parentId + student_classes. */
    public List<Integer> classIdsOfParent(Integer parentId) {
        List<Integer> studentIds = studentRepository.findByParentId(parentId).stream()
                .map(s -> s.getId())
                .toList();
        if (studentIds.isEmpty()) return List.of();
        return studentClassRepository.findActiveClassIdsByStudentIdIn(studentIds);
    }

    /**
     * userId mọi thành viên 1 lớp = GV của lớp + phụ huynh các HS trong lớp.
     * Dùng để push realtime "có tin mới" cho từng thành viên group.
     */
    public List<Integer> classMemberUserIds(Integer classId) {
        LinkedHashSet<Integer> userIds = new LinkedHashSet<>();

        classRepository.findById(classId).ifPresent(c -> {
            if (c.getTeacherId() != null) {
                teacherRepository.findById(c.getTeacherId())
                        .map(t -> t.getUserId()).ifPresent(uid -> { if (uid != null) userIds.add(uid); });
            }
        });

        List<Integer> studentIds = studentClassRepository.findByClassId(classId).stream()
                .filter(sc -> !sc.isWithdrawn())
                .map(sc -> sc.getStudentId())
                .toList();
        if (!studentIds.isEmpty()) {
            List<Integer> parentIds = studentRepository.findAllById(studentIds).stream()
                    .map(s -> s.getParentId())
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
            parentRepository.findAllById(parentIds).forEach(p -> {
                if (p.getUserId() != null) userIds.add(p.getUserId());
            });
        }
        return List.copyOf(userIds);
    }

    // ═══════════════════════ Thành viên & room của user ═══════════════════════

    /**
     * Mọi userId cần được đánh thức khi có tin mới trong một room nhóm bất kỳ.
     *
     * <p>Danh sách này PHẢI phủ đúng tập người mà {@link #isRoomMember} cho vào. Ai đọc
     * được room mà không nằm ở đây thì badge đỏ của họ chỉ cập nhật khi tải lại trang:
     * {@code unread-total} đếm qua {@link #groupRoomsOf} nên vẫn ra số đúng, nhưng cú
     * đẩy realtime không bao giờ tới. Đó là hai đường đi khác nhau tới cùng một con số,
     * và chúng từng lệch nhau — chủ trường và lễ tân chi nhánh bị bỏ sót ở đây.</p>
     */
    public List<Integer> roomMemberUserIds(String room) {
        if (isClassRoom(room)) {
            Integer classId = parseClassId(room);
            return classId != null ? classMemberUserIds(classId) : List.of();
        }
        if (isDeptRoom(room)) {
            DeptRoom d = parseDeptRoom(room);
            if (d == null) return List.of();
            LinkedHashSet<Integer> ids = new LinkedHashSet<>();
            staffRepository.findWithUserByPartnerIdAndRole(d.partnerId(), d.role()).stream()
                    .map(Staff::getUserId)
                    .filter(Objects::nonNull)
                    .forEach(ids::add);
            // Chủ node và chủ root đều vào được kênh phòng ban (xem isDeptMember).
            ids.addAll(ownerUserIdsOf(d.partnerId()));
            return List.copyOf(ids);
        }
        if (isDeskRoom(room)) {
            DeskRoom d = parseDeskRoom(room);
            if (d == null) return List.of();
            LinkedHashSet<Integer> ids = new LinkedHashSet<>();
            ids.add(d.askerUserId());
            // Lễ tân của đúng các node phụ trách người hỏi (P4.5, isDeskMember) — đánh thức
            // ai đọc được, không hơn.
            // ĐVVH của người hỏi không đổi theo node → tính 1 lần cho cả vòng lặp.
            Set<Integer> askerUnits = deskUnitsOf(d.askerUserId(), d.rootId());
            for (Integer nodeId : rootScopeNodeIds(d.rootId())) {
                if (!deskNodeServes(nodeId, d, askerUnits)) continue;
                staffRepository.findWithUserByPartnerIdAndRole(nodeId, FRONT_DESK_ROLE).stream()
                        .map(Staff::getUserId)
                        .filter(Objects::nonNull)
                        .forEach(ids::add);
                if (!nodeId.equals(d.rootId())) {
                    partnerRepository.findById(nodeId).map(Partner::getUserId).ifPresent(ids::add);
                }
            }
            ids.addAll(ownerUserIdsOf(d.rootId()));
            return List.copyOf(ids);
        }
        if (isHqRoom(room)) {
            HqRoom h = parseHqRoom(room);
            if (h == null) return List.of();
            LinkedHashSet<Integer> ids = new LinkedHashSet<>();
            ids.add(h.askerUserId());
            ids.addAll(systemAdminUserIds());
            return List.copyOf(ids);
        }
        return List.of();
    }

    /** userId mọi SYSTEM_ADMIN — phía trực hàng đợi {@code hq_}. */
    public List<Integer> systemAdminUserIds() {
        return userRepository.findByRole(UserRole.SYSTEM_ADMIN).stream()
                .map(u -> u.getId())
                .filter(Objects::nonNull)
                .distinct()
                .toList();
    }

    /** Room {@code hq_} đã có ít nhất một tin — hộp thư của quản trị viên MoovPark. */
    public List<String> openHqRooms() {
        return messageRepository.findDistinctRoomNamesByPrefix(HQ_ROOM_PREFIX);
    }

    /** Root + mọi chi nhánh con trực tiếp — cùng phạm vi mà {@link #nodeInRootScope} chấp nhận. */
    private List<Integer> rootScopeNodeIds(Integer rootId) {
        if (rootId == null) return List.of();
        LinkedHashSet<Integer> ids = new LinkedHashSet<>();
        ids.add(rootId);
        partnerRepository.findByParentId(rootId).forEach(p -> ids.add(p.getId()));
        return List.copyOf(ids);
    }

    /**
     * userId của chủ node và của chủ root — hai người cùng đọc được room của node này
     * ({@link #ownsNodeOrChild}). Bỏ qua Partner chưa gắn tài khoản đăng nhập.
     */
    private List<Integer> ownerUserIdsOf(Integer nodeId) {
        if (nodeId == null) return List.of();
        LinkedHashSet<Integer> ids = new LinkedHashSet<>();
        partnerRepository.findById(nodeId).ifPresent(node -> {
            if (node.getUserId() != null) ids.add(node.getUserId());
            if (node.getParentId() != null) {
                partnerRepository.findById(node.getParentId()).ifPresent(root -> {
                    if (root.getUserId() != null) ids.add(root.getUserId());
                });
            }
        });
        return List.copyOf(ids);
    }

    /**
     * Mọi room nhóm user thuộc về — nguồn cho badge tổng chưa đọc.
     *
     * <p>Hàng đợi lễ tân chỉ liệt kê room ĐÃ có tin nhắn: một trường 2000 phụ huynh có
     * 2000 room tiềm năng, và 1997 trong số đó trống rỗng.</p>
     */
    public List<String> groupRoomsOf(Integer userId) {
        if (userId == null) return List.of();
        List<String> rooms = new ArrayList<>();

        Optional<Staff> staff = staffRepository.findByUserId(userId);
        if (staff.isPresent()) {
            Staff s = staff.get();
            if (s.getRole() != null) rooms.add(deptRoom(s.getPartnerId(), s.getRole()));
            if (s.getRole() == FRONT_DESK_ROLE) {
                rooms.addAll(visibleDeskRooms(userId, rootOf(s.getPartnerId())));
            }
            if (s.getPartnerId() != null) rooms.add(hqRoom(s.getPartnerId(), userId));
            return rooms;
        }

        Optional<Partner> owner = partnerRepository.findByUserId(userId);
        if (owner.isPresent()) {
            Integer nodeId = owner.get().getId();
            for (StaffRole role : StaffRole.values()) {
                rooms.add(deptRoom(nodeId, role));
            }
            rooms.addAll(visibleDeskRooms(userId, rootOf(nodeId)));
            rooms.add(hqRoom(nodeId, userId));
            return rooms;
        }

        // Quản trị viên MoovPark không có hồ sơ tenant nào — room của họ là mọi hàng
        // đợi hỗ trợ đang mở. Chỉ liệt kê room ĐÃ có tin, như openDeskRooms.
        if (isSystemAdmin(userId)) {
            rooms.addAll(openHqRooms());
            return rooms;
        }

        // Phụ huynh / giáo viên: nhóm lớp + hàng đợi "Nhà trường" của chính họ.
        rooms.addAll(classRoomsOf(userId));
        String desk = deskRoomFor(userId);
        if (desk != null) rooms.add(desk);
        return rooms;
    }

    /**
     * Room hàng đợi "Nhà trường" của chính user này — dành cho phụ huynh / giáo viên.
     * Null với staff và chủ trường: họ là phía TRẢ LỜI hàng đợi, không phải phía hỏi.
     *
     * <p>Phụ huynh neo ở node (có thể là chi nhánh) nên phải quy về root; giáo viên đã
     * mang sẵn {@code rootTenantId}.</p>
     */
    public String deskRoomFor(Integer userId) {
        if (userId == null) return null;

        Optional<String> viaParent = parentRepository.findByUserId(userId)
                .map(p -> deskRoom(rootOf(p.getPartnerId()), userId));
        if (viaParent.isPresent()) return viaParent.get();

        return teacherRepository.findByUserId(userId)
                .map(t -> t.getRootTenantId() != null ? deskRoom(t.getRootTenantId(), userId) : null)
                .orElse(null);
    }

    /** {@link #openDeskRooms} lọc theo người xem — P4.5: chỉ hàng đợi của đơn vị mình. */
    public List<String> visibleDeskRooms(Integer userId, Integer rootId) {
        // Cùng luật với isDeskMember cho từng room, nhưng người xem chỉ tra 1 lần và ĐVVH của mọi
        // người hỏi tính theo lô. Trước đây mỗi room tốn 4–6 câu, mà hàm này chạy trong badge chưa
        // đọc của lễ tân/chủ trường (docs/PERFORMANCE_N_PLUS_ONE_AUDIT.md §3.1).
        List<String> open = openDeskRooms(rootId);
        Map<String, DeskRoom> parsed = new java.util.LinkedHashMap<>();
        for (String room : open) {
            DeskRoom d = parseDeskRoom(room);
            if (d != null) parsed.put(room, d);
        }
        List<DeskRoom> others = parsed.values().stream().filter(d -> !userId.equals(d.askerUserId())).toList();
        if (others.isEmpty()) return List.copyOf(parsed.keySet());

        Optional<Staff> staff = staffRepository.findByUserId(userId);
        Integer viewerNode;
        boolean staffCanServe;
        if (staff.isPresent()) {
            viewerNode = staff.get().getPartnerId();
            staffCanServe = staff.get().getRole() == FRONT_DESK_ROLE;
        } else {
            viewerNode = partnerRepository.findByUserId(userId).map(Partner::getId).orElse(null);
            staffCanServe = false;
        }
        Map<Integer, Boolean> inScope = new java.util.HashMap<>();
        java.util.function.Function<Integer, Boolean> nodeInScope =
                root -> inScope.computeIfAbsent(root, r -> nodeInRootScope(viewerNode, r));

        // Chỉ room còn phải xét "đơn vị có phục vụ người hỏi không" mới cần ĐVVH.
        List<DeskRoom> needUnits = viewerNode == null ? List.of() : others.stream()
                .filter(d -> staff.isPresent()
                        ? staffCanServe && nodeInScope.apply(d.rootId())
                        : !viewerNode.equals(d.rootId()) && nodeInScope.apply(d.rootId()))
                .distinct()
                .toList();
        Map<DeskRoom, Set<Integer>> units = deskUnitsOfAll(needUnits);

        return parsed.entrySet().stream()
                .filter(e -> {
                    DeskRoom d = e.getValue();
                    if (userId.equals(d.askerUserId())) return true;
                    if (staff.isPresent()) {
                        return staffCanServe && nodeInScope.apply(d.rootId())
                                && deskNodeServes(viewerNode, d, units.get(d));
                    }
                    if (viewerNode == null) return false;
                    if (viewerNode.equals(d.rootId())) return true;
                    return nodeInScope.apply(d.rootId()) && deskNodeServes(viewerNode, d, units.get(d));
                })
                .map(Map.Entry::getKey)
                .toList();
    }

    /** Room hàng đợi đã có ít nhất một tin, thuộc một trường. */
    public List<String> openDeskRooms(Integer rootId) {
        if (rootId == null) return List.of();
        return messageRepository.findDistinctRoomNamesByPrefix(DESK_ROOM_PREFIX + rootId + "_");
    }

    /** Root của một node: chính nó nếu là root, ngược lại là cha. */
    public Integer rootOf(Integer nodeId) {
        if (nodeId == null) return null;
        return partnerRepository.findById(nodeId)
                .map(p -> p.getParentId() != null ? p.getParentId() : p.getId())
                .orElse(nodeId);
    }

    /** Tenant root derived from the authenticated user's persisted profile. */
    public Integer rootIdForUser(Integer userId) {
        if (userId == null) return null;
        var staff = staffRepository.findByUserId(userId);
        if (staff.isPresent()) return rootOf(staff.get().getPartnerId());
        var owner = partnerRepository.findByUserId(userId);
        if (owner.isPresent()) return owner.get().resolveTenantRootId();
        var parent = parentRepository.findByUserId(userId);
        if (parent.isPresent()) return rootOf(parent.get().getPartnerId());
        return teacherRepository.findByUserId(userId).map(t -> t.getRootTenantId()).orElse(null);
    }

    /** Persisted partner metadata for a group room; never trust the client's partnerId. */
    public Integer partnerIdForRoom(String room) {
        Integer classId = parseClassId(room);
        if (classId != null) return classRepository.findById(classId).map(ClassEntity::getPartnerId).orElse(null);
        DeptRoom dept = parseDeptRoom(room);
        if (dept != null) return dept.partnerId();
        DeskRoom desk = parseDeskRoom(room);
        if (desk != null) return desk.rootId();
        // hq_: partner_id của tin = node của người hỏi, KỂ CẢ khi người gửi là
        // SYSTEM_ADMIN (họ không thuộc partner nào; messages.partner_id là NOT NULL).
        HqRoom hq = parseHqRoom(room);
        return hq != null ? hq.nodeId() : null;
    }

    /** Direct chat is allowed within one school, with parent/teacher pairs requiring a shared class. */
    public boolean canDirectMessage(Integer senderUserId, Integer receiverUserId) {
        if (senderUserId == null || receiverUserId == null || senderUserId.equals(receiverUserId)) return false;
        Integer senderRoot = rootIdForUser(senderUserId);
        Integer receiverRoot = rootIdForUser(receiverUserId);
        if (senderRoot == null || !senderRoot.equals(receiverRoot)) return false;

        var senderParent = parentRepository.findByUserId(senderUserId);
        var receiverParent = parentRepository.findByUserId(receiverUserId);
        var senderTeacher = teacherRepository.findByUserId(senderUserId);
        var receiverTeacher = teacherRepository.findByUserId(receiverUserId);
        if (senderParent.isPresent() && receiverTeacher.isPresent()) {
            return parentAndTeacherShareClass(senderParent.get().getId(), receiverTeacher.get().getId());
        }
        if (receiverParent.isPresent() && senderTeacher.isPresent()) {
            return parentAndTeacherShareClass(receiverParent.get().getId(), senderTeacher.get().getId());
        }
        // Staff/owners within the same school may use the web messaging hub.
        return staffRepository.findByUserId(senderUserId).isPresent()
                || staffRepository.findByUserId(receiverUserId).isPresent()
                || partnerRepository.findByUserId(senderUserId).isPresent()
                || partnerRepository.findByUserId(receiverUserId).isPresent();
    }

    private boolean parentAndTeacherShareClass(Integer parentId, Integer teacherId) {
        List<Integer> parentClassIds = classIdsOfParent(parentId);
        if (parentClassIds.isEmpty()) return false;
        return classRepository.findByTeacherId(teacherId).stream()
                .map(ClassEntity::getId).anyMatch(parentClassIds::contains);
    }

    private List<String> classRoomsOf(Integer userId) {
        List<Integer> classIds = new ArrayList<>();
        teacherRepository.findByUserId(userId).ifPresent(t ->
                classRepository.findByTeacherId(t.getId()).stream()
                        .map(ClassEntity::getId)
                        .forEach(classIds::add));
        parentRepository.findByUserId(userId)
                .ifPresent(p -> classIds.addAll(classIdsOfParent(p.getId())));
        return classIds.stream().distinct().map(id -> CLASS_ROOM_PREFIX + id).toList();
    }
}
