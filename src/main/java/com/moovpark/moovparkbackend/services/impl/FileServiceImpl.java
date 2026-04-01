/*
 * @(#) $(NAME).java    1.0     4/1/2026
 *
 * Copyright (c) 2026 IUH. All rights reserved.
 */

package com.moovpark.moovparkbackend.services.impl;

/*
 * @description
 * @author: Tran Tan Dat
 * @version: 1.0
 * @created: 01-April-2026 9:10 AM
 */

import com.moovpark.moovparkbackend.services.FileService;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileServiceImpl implements FileService {



    @Override
    public String saveFile(MultipartFile file, String folder) {
        return "";
    }

    @Override
    public void deleteFile(String path) {

    }
}
