package com.moovpark.moovparkbackend.services.impl;

import com.moovpark.moovparkbackend.dto.response.ParentResponses.ParentDto;
import com.moovpark.moovparkbackend.dto.response.ParentResponses.StudentOfParentDto;
import com.moovpark.moovparkbackend.models.Parent;
import com.moovpark.moovparkbackend.repositories.ParentRepository;
import com.moovpark.moovparkbackend.repositories.StudentRepository;
import com.moovpark.moovparkbackend.repositories.UserRepository;
import com.moovpark.moovparkbackend.services.ParentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * ParentServiceImpl — Implementation của {@link ParentService}.
 *
 * <p>WHY đặt trong package {@code services.impl}: tuân theo quy ước
 * phân tách interface/impl đã tồn tại trong project (TeacherServiceImpl,
 * ScheduleServiceImpl, ...). Giúp Spring IoC container tự wire impl vào
 * interface mà Controller không biết concrete class.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ParentServiceImpl implements ParentService {

    private final ParentRepository parentRepository;
    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final com.moovpark.moovparkbackend.services.GuardianAccessService guardianAccess;

    @Override
    @Transactional(readOnly = true)
    public Optional<ParentDto> findByUsername(String username) {
        // WHY flatMap: chain 2 Optional query, nếu 1 trong 2 empty → trả về empty.
        //      findWithPartnerByUserId dùng @EntityGraph để tránh lazy-load N+1
        //      khi lỡ có code downstream truy cập partner.
        return userRepository.findByUsername(username)
                .flatMap(user -> parentRepository.findWithPartnerByUserId(user.getId()))
                .map(ParentDto::from);
    }

    @Override
    @Transactional
    public ParentDto updateProfile(Integer id, String fullName, String phone,
                                   String email, String address, String preferredLang) {
        Parent parent = parentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Parent not found with id: " + id));

        // WHY check null: partial update — client chỉ gửi field muốn đổi,
        //      các field còn lại null sẽ bỏ qua (không ghi đè thành null trong DB).
        if (fullName != null) parent.setFullName(fullName);
        if (phone    != null) parent.setPhone(phone);
        if (email    != null) parent.setEmail(email);
        if (address  != null) parent.setAddress(address);
        if (preferredLang != null) parent.setPreferredLang(preferredLang);

        // save() không bắt buộc vì @Transactional + dirty check của Hibernate
        // sẽ tự flush — nhưng gọi explicit cho rõ ý, đỡ bug do detach/merge.
        Parent saved = parentRepository.save(parent);
        log.debug("Parent {} profile updated", id);
        return ParentDto.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StudentOfParentDto> listStudentsByParent(Integer parentId) {
        // WHY findByParentId (derived query): đơn giản, ko cần JOIN nặng — mobile
        //      chỉ hiển thị basic info của từng con.
        // TC-C-02: gồm cả con của người khác mà phụ huynh này là người giám hộ phụ được quyền xem.
        return studentRepository.findAllById(guardianAccess.viewableStudentIds(parentId)).stream()
                .map(StudentOfParentDto::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ParentDto> findParentsByStudentIds(List<Integer> studentIds, Integer partnerId) {
        if (studentIds == null || studentIds.isEmpty()) return List.of();

        // Bước 1: lấy distinct parentIds từ students (scope theo partner để tránh leak).
        List<Integer> parentIds = studentRepository
                .findParentIdsByStudentIdsAndRootTenantId(studentIds, partnerId);

        if (parentIds.isEmpty()) return List.of();

        // Bước 2: fetch Parent theo list id + partner scope.
        return parentRepository.findByPartnerIdAndIdIn(partnerId, parentIds).stream()
                .map(ParentDto::from)
                .toList();
    }
}
