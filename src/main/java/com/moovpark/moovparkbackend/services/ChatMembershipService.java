package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.ClassEntity;
import com.moovpark.moovparkbackend.models.Partner;
import com.moovpark.moovparkbackend.models.Staff;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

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
 * </ul>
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

    public static String hqRoom(Integer rootId) {
        return HQ_ROOM_PREFIX + rootId;
    }

    /** Parse rootId từ room "hq_<rootId>". Null nếu sai format. */
    public Integer parseHqRootId(String room) {
        if (!isHqRoom(room)) return null;
        try {
            return Integer.parseInt(room.substring(HQ_ROOM_PREFIX.length()));
        } catch (NumberFormatException | IndexOutOfBoundsException e) {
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
            Integer rootId = parseHqRootId(room);
            return rootId != null && isHqMember(userId, rootId);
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
     * Người hỏi, HOẶC lễ tân của trường, HOẶC chủ trường.
     *
     * <p>Lễ tân chi nhánh cũng thấy hàng đợi của root: với phụ huynh, một trường nhiều
     * chi nhánh vẫn là một trường, và tin nhắn không nên chết vì hôm đó lễ tân ở root
     * nghỉ phép.</p>
     */
    private boolean isDeskMember(Integer userId, DeskRoom room) {
        if (userId.equals(room.askerUserId())) return true;

        Optional<Staff> staff = staffRepository.findByUserId(userId);
        if (staff.isPresent()) {
            Staff s = staff.get();
            return s.getRole() == FRONT_DESK_ROLE && nodeInRootScope(s.getPartnerId(), room.rootId());
        }
        return ownsNodeOrChild(userId, room.rootId());
    }

    /**
     * Nhân sự của tenant (chủ CENTER/COMPLEX, chủ PARTNER/ZONE con, staff), HOẶC
     * quản trị viên MoovPark.
     *
     * <p>WHY loại phụ huynh và giáo viên: kênh này là đường dây vận hành giữa trung
     * tâm và nhà cung cấp phần mềm. Khách hàng cuối hỏi trung tâm qua
     * {@code desk_}, không hỏi thẳng MoovPark — mở cho họ là biến hàng đợi B2B
     * thành hàng đợi B2C mà không ai bố trí người trực.</p>
     *
     * <p>Thứ tự kiểm CỐ Ý: staff trước, rồi chủ node, rồi SYSTEM_ADMIN. Người kiêm
     * nhiệm chỉ cần khớp một nhánh; SYSTEM_ADMIN xét cuối vì đó là truy vấn duy
     * nhất phải đụng bảng user_roles.</p>
     */
    public boolean isHqMember(Integer userId, Integer rootId) {
        if (userId == null || rootId == null) return false;

        Optional<Staff> staff = staffRepository.findByUserId(userId);
        if (staff.isPresent() && rootId.equals(rootOf(staff.get().getPartnerId()))) return true;

        Optional<Partner> owner = partnerRepository.findByUserId(userId);
        if (owner.isPresent() && rootId.equals(owner.get().resolveTenantRootId())) return true;

        return isSystemAdmin(userId);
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
            // Lễ tân của MỌI node trong phạm vi root, không riêng root: isDeskMember cho
            // lễ tân chi nhánh vào, nên họ cũng phải được đánh thức.
            for (Integer nodeId : rootScopeNodeIds(d.rootId())) {
                staffRepository.findWithUserByPartnerIdAndRole(nodeId, FRONT_DESK_ROLE).stream()
                        .map(Staff::getUserId)
                        .filter(Objects::nonNull)
                        .forEach(ids::add);
            }
            ids.addAll(ownerUserIdsOf(d.rootId()));
            return List.copyOf(ids);
        }
        if (isHqRoom(room)) {
            Integer rootId = parseHqRootId(room);
            return rootId != null ? hqMemberUserIds(rootId) : List.of();
        }
        return List.of();
    }

    /**
     * Phủ đúng tập mà {@link #isHqMember} cho vào: staff + chủ node trong phạm vi
     * root, cộng toàn bộ quản trị viên MoovPark.
     */
    public List<Integer> hqMemberUserIds(Integer rootId) {
        if (rootId == null) return List.of();
        LinkedHashSet<Integer> ids = new LinkedHashSet<>();
        for (Integer nodeId : rootScopeNodeIds(rootId)) {
            staffRepository.findActiveWithUserByPartnerId(nodeId).stream()
                    .map(Staff::getUserId)
                    .filter(Objects::nonNull)
                    .forEach(ids::add);
            partnerRepository.findById(nodeId).ifPresent(node -> {
                if (node.getUserId() != null) ids.add(node.getUserId());
            });
        }
        ids.addAll(systemAdminUserIds());
        return List.copyOf(ids);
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
                rooms.addAll(openDeskRooms(rootOf(s.getPartnerId())));
            }
            Integer staffRoot = rootOf(s.getPartnerId());
            if (staffRoot != null) rooms.add(hqRoom(staffRoot));
            return rooms;
        }

        Optional<Partner> owner = partnerRepository.findByUserId(userId);
        if (owner.isPresent()) {
            Integer nodeId = owner.get().getId();
            for (StaffRole role : StaffRole.values()) {
                rooms.add(deptRoom(nodeId, role));
            }
            rooms.addAll(openDeskRooms(rootOf(nodeId)));
            Integer ownerRoot = owner.get().resolveTenantRootId();
            if (ownerRoot != null) rooms.add(hqRoom(ownerRoot));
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
        // hq_: partner_id của tin = tenant hỏi, KỂ CẢ khi người gửi là SYSTEM_ADMIN
        // (họ không thuộc partner nào; cột messages.partner_id là NOT NULL).
        return parseHqRootId(room);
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
