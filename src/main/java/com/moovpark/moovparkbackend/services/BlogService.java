package com.moovpark.moovparkbackend.services;

import com.moovpark.moovparkbackend.models.BlogPost;

import java.util.List;

public interface BlogService {

    /** Public: danh sach bai da publish (localized, KHONG kem content body). */
    List<BlogPost> getPublicPosts(Integer partnerId, String lang);

    /** Public: chi tiet 1 bai theo slug (localized, kem content). */
    BlogPost getPublicPostBySlug(Integer partnerId, String slug, String lang);

    /** Admin: tat ca bai cua partner (source lang, kem content). */
    List<BlogPost> getAdminPosts(Integer partnerId);

    BlogPost createPost(BlogPost post);

    BlogPost updatePost(Integer id, BlogPost post);

    void deletePost(Integer id);
}
