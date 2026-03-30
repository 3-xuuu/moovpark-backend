import os
import re
import shutil

# This script moves service classes into 'impl' namespace and generates their Interface counterpart.

services_dir = r"d:\src_moovpark\be\moovpark-backend\src\main\java\com\moovpark\moovparkbackend\services"
impl_dir = os.path.join(services_dir, "impl")

os.makedirs(impl_dir, exist_ok=True)

# RegEx để bắt method signature. Hạn chế: không hỗ trợ method ném exception, generic param... nếu không chỉnh regex tốt.
# Ta sẽ duyệt các file bằng AST thay vì regex nếu có thể, hoặc đơn giản là dùng Regex đơn giản.
# Vì là python không có javalang sẵn. Nên regex: bắt các block
method_regex = re.compile(
    r'^[ \t]*'                     # start of line with spaces
    r'(?:@[\w]+\(?.*?\)?\s*)*'    # any annotations above method
    r'^[ \t]*'                     # leading spaces
    r'(?:@[\w]+\(?.*?\)?\s+)*'    # inline annotations
    r'public\s+'                   # modifier 'public'
    r'(?!class|interface|enum|record)'  # exclude class modifier
    r'(<[^>]+>\s+)?'               # optional generic type parameters
    r'([\w\<\>\[\]\?,\s]+)\s+'     # return type
    r'(\w+)\s*'                    # method name
    r'\('                          # open parentheses
    r'([^)]*)'                     # method arguments
    r'\)'                          # close parentheses
    r'(\s*throws\s+[\w,\s]+)?'     # optional throws
    r'\s*\{',                      # opening curly brace
    re.MULTILINE
)

def extract_imports(text):
    return re.findall(r'^import\s+.*;', text, re.MULTILINE)

def main():
    for f in os.listdir(services_dir):
        if not f.endswith('Service.java'): continue
        
        file_path = os.path.join(services_dir, f)
        if not os.path.isfile(file_path): continue
        
        with open(file_path, 'r', encoding='utf-8') as file:
            content = file.read()
        
        # skip if already an interface (shouldn't be, but just in case)
        if "public interface" in content: continue
        
        class_name = f.replace('.java', '')
        impl_name = class_name + "Impl"
        
        # Change class declaration: "public class XService" -> "public class XServiceImpl implements XService"
        new_content = re.sub(
            r'public\s+class\s+' + class_name + r'\b',
            f'public class {impl_name} implements {class_name}',
            content
        )
        
        # update the package context or any self-references if needed.
        # But wait, does it have constructors? We need to remap constructors.
        new_content = re.sub(
            r'\b' + class_name + r'\s*\(',
            f'{impl_name}(',
            new_content
        )
        # Update package to impl
        new_content = new_content.replace('package com.moovpark.moovparkbackend.services;', 'package com.moovpark.moovparkbackend.services.impl;\n\nimport com.moovpark.moovparkbackend.services.' + class_name + ';')
        
        # Find methods
        interfaces_methods = []
        for match in method_regex.finditer(content):
            ret_type = match.group(2).strip()
            method_name = match.group(3).strip()
            args = match.group(4).strip()
            throws_clause = match.group(5) or ""
            
            # If constructor, skip
            if method_name == class_name: continue
            
            interfaces_methods.append(f"    {ret_type} {method_name}({args}){throws_clause};")
            
        imports = "\n".join(extract_imports(content))
        
        # Generate Interface
        interface_content = f"""package com.moovpark.moovparkbackend.services;

{imports}

public interface {class_name} {{
"""
        interface_content += "\n".join(interfaces_methods)
        interface_content += "\n}\n"
        
        # Write Interface to old location
        with open(file_path, 'w', encoding='utf-8') as file:
            file.write(interface_content)
        
        # Write Impl to impl location
        impl_path = os.path.join(impl_dir, impl_name + '.java')
        with open(impl_path, 'w', encoding='utf-8') as file:
            file.write(new_content)
            
        print(f"Refactored {class_name} to interface and {impl_name}!")

if __name__ == "__main__":
    main()
