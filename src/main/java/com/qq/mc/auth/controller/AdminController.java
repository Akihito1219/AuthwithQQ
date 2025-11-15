package com.qq.mc.auth.controller;

import com.qq.mc.auth.entity.PlayerBinding;
import com.qq.mc.auth.service.BindingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {

    @Autowired
    private BindingService bindingService;

    /**
     * 显示所有绑定记录的列表。
     */
    @GetMapping("/bindings")
    public String listBindings(@RequestParam(value = "query", required = false) String query, Model model) {
        List<PlayerBinding> bindings;
        if (query != null && !query.trim().isEmpty()) {
            bindings = bindingService.searchBindings(query);
            model.addAttribute("query", query);
        } else {
            bindings = bindingService.getAllBindings();
        }
        model.addAttribute("bindings", bindings);
        return "admin/binding_list";
    }

    /**
     * 删除（解绑）记录。
     */
    @PostMapping("/bindings/delete/{mcName}")
    public String deleteBinding(@PathVariable String mcName, RedirectAttributes redirectAttributes) {
        bindingService.deleteBinding(mcName);
        redirectAttributes.addFlashAttribute("message", "成功解绑玩家: " + mcName);
        return "redirect:/admin/bindings";
    }

    /**
     * 导出所有绑定记录为 CSV 文件。
     */
    @GetMapping("/bindings/export")
    public void exportBindings(HttpServletResponse response) throws IOException {
        // 设置 Content-Type 和字符集为 UTF-8
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=\"player_bindings.csv\"");

        List<PlayerBinding> bindings = bindingService.getAllBindings();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        // 使用 OutputStreamWriter 确保 UTF-8 编码，并写入 BOM
        try (java.io.OutputStreamWriter writer = new java.io.OutputStreamWriter(response.getOutputStream(), java.nio.charset.StandardCharsets.UTF_8)) {
            // 写入 UTF-8 BOM (可选，但有助于 Excel 识别中文)
            writer.write('\ufeff');
            
            // CSV Header
            writer.write("MC Player Name,QQ ID,QQ Nickname,Student ID,Name,School,Grade,College,Major,Is Member,Position,Bind Date\n");

            // CSV Data
            for (PlayerBinding binding : bindings) {
                String bindDateStr = binding.getBindDate() != null ? binding.getBindDate().format(formatter) : "";
                String studentIdStr = binding.getStudentId() != null ? binding.getStudentId().toString() : "";
                String isMemberStr = binding.getIsMember() != null ? binding.getIsMember().toString() : "";
                
                writer.write(String.format("%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s,%s\n",
                    binding.getMcName(),
                    binding.getQqId(),
                    binding.getQqNickname() != null ? binding.getQqNickname() : "",
                    studentIdStr,
                    binding.getName() != null ? binding.getName() : "",
                    binding.getSchool() != null ? binding.getSchool() : "",
                    binding.getGrade() != null ? binding.getGrade() : "",
                    binding.getCollege() != null ? binding.getCollege() : "",
                    binding.getMajor() != null ? binding.getMajor() : "",
                    isMemberStr,
                    binding.getPosition() != null ? binding.getPosition() : "",
                    bindDateStr
                ));
            }
        }
    }

    /**
     * 显示新增/批量新增绑定记录的表单。
     */
    @GetMapping("/bindings/add")
    public String addBindingForm() {
        return "admin/add_binding";
    }

    /**
     * 处理单个新增绑定记录的请求。
     */
    @PostMapping("/bindings/add/single")
    public String addBinding(@RequestParam("mcName") String mcName,
                             @RequestParam("qqId") String qqId,
                             @RequestParam(value = "qqNickname", required = false) String qqNickname,
                             @RequestParam(value = "studentId", required = false) String studentIdStr,
                             @RequestParam(value = "name", required = false) String name,
                             @RequestParam(value = "school", required = false) String school,
                             @RequestParam(value = "grade", required = false) String grade,
                             @RequestParam(value = "college", required = false) String college,
                             @RequestParam(value = "major", required = false) String major,
                             @RequestParam(value = "isMember", required = false) String isMemberStr,
                             @RequestParam(value = "position", required = false) String position,
                             RedirectAttributes redirectAttributes) {
        
        PlayerBinding newBinding = new PlayerBinding(mcName, qqId, null);
        newBinding.setQqNickname(qqNickname);
        newBinding.setName(name);
        newBinding.setSchool(school);
        newBinding.setGrade(grade);
        newBinding.setCollege(college);
        newBinding.setMajor(major);
        newBinding.setPosition(position);

        try {
            if (studentIdStr != null && !studentIdStr.isEmpty()) {
                newBinding.setStudentId(Integer.parseInt(studentIdStr));
            }
            if (isMemberStr != null && !isMemberStr.isEmpty()) {
                newBinding.setIsMember(Boolean.parseBoolean(isMemberStr));
            }
        } catch (NumberFormatException e) {
            redirectAttributes.addFlashAttribute("error", "新增失败，学号或是否成员格式不正确。");
            return "redirect:/admin/bindings";
        }

        boolean success = bindingService.addBinding(newBinding);
        
        if (success) {
            redirectAttributes.addFlashAttribute("message", "成功新增绑定: " + mcName + " / " + qqId);
        } else {
            redirectAttributes.addFlashAttribute("error", "新增失败，MC 玩家名或 QQ ID 已被占用。");
        }
        
        return "redirect:/admin/bindings";
    }

    /**
     * 处理批量新增绑定记录的请求。
     * 期望输入格式为多行 "mcName,qqId"
     */
    @PostMapping("/bindings/add/batch")
    public String batchAddBindings(@RequestParam("batchData") String batchData,
                                   RedirectAttributes redirectAttributes) {
        
        java.util.List<PlayerBinding> bindingsToAdd = new java.util.ArrayList<>();
        String[] lines = batchData.split("\\r?\\n");
        
        for (String line : lines) {
            String trimmedLine = line.trim();
            if (trimmedLine.isEmpty()) continue;

            // 期望格式: MC玩家名,QQID,QQ昵称,学号(整数),姓名,学校,年级,学院,专业,是否成员(true/false),职位
            String[] parts = trimmedLine.split(",", -1); // -1 ensures trailing empty strings are included
            
            // 至少需要 MC Name 和 QQ ID (parts.length >= 2)
            if (parts.length >= 2) {
                String mcName = parts[0].trim();
                String qqId = parts[1].trim();
                
                if (!mcName.isEmpty() && !qqId.isEmpty()) {
                    PlayerBinding newBinding = new PlayerBinding(mcName, qqId, null);
                    
                    try {
                        // 字段索引: 2=qqNickname, 3=studentId, 4=name, 5=school, 6=grade, 7=college, 8=major, 9=isMember, 10=position
                        
                        if (parts.length > 2 && !parts[2].trim().isEmpty()) newBinding.setQqNickname(parts[2].trim());
                        
                        if (parts.length > 3 && !parts[3].trim().isEmpty()) {
                            newBinding.setStudentId(Integer.parseInt(parts[3].trim()));
                        }
                        
                        if (parts.length > 4 && !parts[4].trim().isEmpty()) newBinding.setName(parts[4].trim());
                        if (parts.length > 5 && !parts[5].trim().isEmpty()) newBinding.setSchool(parts[5].trim());
                        if (parts.length > 6 && !parts[6].trim().isEmpty()) newBinding.setGrade(parts[6].trim());
                        if (parts.length > 7 && !parts[7].trim().isEmpty()) newBinding.setCollege(parts[7].trim());
                        if (parts.length > 8 && !parts[8].trim().isEmpty()) newBinding.setMajor(parts[8].trim());
                        
                        if (parts.length > 9 && !parts[9].trim().isEmpty()) {
                            newBinding.setIsMember(Boolean.parseBoolean(parts[9].trim()));
                        }
                        
                        if (parts.length > 10 && !parts[10].trim().isEmpty()) newBinding.setPosition(parts[10].trim());
                        
                        bindingsToAdd.add(newBinding);
                        
                    } catch (NumberFormatException e) {
                        // 忽略格式错误的行，继续处理下一行
                        System.err.println("Skipping batch line due to format error: " + trimmedLine);
                    }
                }
            }
        }

        int successCount = bindingService.batchAddBindings(bindingsToAdd);
        int totalCount = bindingsToAdd.size();

        if (successCount > 0) {
            redirectAttributes.addFlashAttribute("message", "批量新增完成。总共处理 " + totalCount + " 条记录，成功新增 " + successCount + " 条。");
        } else if (totalCount > 0) {
            redirectAttributes.addFlashAttribute("error", "批量新增失败，所有记录均存在冲突或格式错误。");
        } else {
            redirectAttributes.addFlashAttribute("error", "未检测到有效的新增数据。");
        }
        
        return "redirect:/admin/bindings";
    }

    /**
     * 显示修改绑定记录的表单。
     */
    @GetMapping("/bindings/edit/{mcName}")
    public String editBindingForm(@PathVariable String mcName, Model model) {
        bindingService.getBindingByMcName(mcName).ifPresent(binding -> {
            model.addAttribute("binding", binding);
        });
        // 如果找不到，模板会显示错误或空表单
        return "admin/edit_binding";
    }

    /**
     * 处理修改绑定记录的请求。
     */
    @PostMapping("/bindings/update")
    public String updateBindingFull(@RequestParam("oldMcName") String oldMcName,
                                    @RequestParam("newMcName") String newMcName,
                                    @RequestParam("newQqId") String newQqId,
                                    @RequestParam(value = "qqNickname", required = false) String qqNickname,
                                    @RequestParam(value = "studentId", required = false) String studentIdStr,
                                    @RequestParam(value = "name", required = false) String name,
                                    @RequestParam(value = "school", required = false) String school,
                                    @RequestParam(value = "grade", required = false) String grade,
                                    @RequestParam(value = "college", required = false) String college,
                                    @RequestParam(value = "major", required = false) String major,
                                    @RequestParam(value = "isMember", required = false) String isMemberStr,
                                    @RequestParam(value = "position", required = false) String position,
                                    RedirectAttributes redirectAttributes) {
        
        PlayerBinding updatedBinding = new PlayerBinding(newMcName, newQqId, null);
        updatedBinding.setQqNickname(qqNickname);
        updatedBinding.setName(name);
        updatedBinding.setSchool(school);
        updatedBinding.setGrade(grade);
        updatedBinding.setCollege(college);
        updatedBinding.setMajor(major);
        updatedBinding.setPosition(position);

        try {
            if (studentIdStr != null && !studentIdStr.isEmpty()) {
                updatedBinding.setStudentId(Integer.parseInt(studentIdStr));
            }
            if (isMemberStr != null && !isMemberStr.isEmpty()) {
                updatedBinding.setIsMember(Boolean.parseBoolean(isMemberStr));
            }
        } catch (NumberFormatException e) {
            redirectAttributes.addFlashAttribute("error", "更新失败，学号或是否成员格式不正确。");
            return "redirect:/admin/bindings";
        }

        boolean success = bindingService.updateBindingFull(oldMcName, updatedBinding);
        
        if (success) {
            redirectAttributes.addFlashAttribute("message", "成功更新绑定记录: " + oldMcName + " -> " + newMcName + " / " + newQqId);
        } else {
            // 失败可能是因为旧记录不存在，或新 MC/QQ ID 冲突
            redirectAttributes.addFlashAttribute("error", "更新失败，请检查新 MC 玩家名或 QQ ID 是否已被占用，或旧记录是否存在。");
        }
        
        return "redirect:/admin/bindings";
    }
}