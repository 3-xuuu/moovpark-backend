package com.moovpark.moovparkbackend.models;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.*;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@EqualsAndHashCode
@NoArgsConstructor
@AllArgsConstructor
public class ParentClassKey implements Serializable {

    @Column(name = "parent_id")
    private Integer parentId;

    @Column(name = "class_id")
    private Integer classId;
}
