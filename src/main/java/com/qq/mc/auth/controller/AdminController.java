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
        response.setContentType("text/csv");
        response.setHeader("Content-Disposition", "attachment; filename=\"player_bindings.csv\"");

        List<PlayerBinding> bindings = bindingService.getAllBindings();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        try (java.io.PrintWriter writer = response.getWriter()) {
            // CSV Header
            writer.println("MC Player Name,QQ ID,Bind Date");

            // CSV Data
            for (PlayerBinding binding : bindings) {
                String bindDateStr = binding.getBindDate() != null ? binding.getBindDate().format(formatter) : "";
                writer.printf("%s,%s,%s\n", binding.getMcName(), binding.getQqId(), bindDateStr);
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

            String[] parts = trimmedLine.split(",", 2);
            if (parts.length == 2) {
                String mcName = parts[0].trim();
                String qqId = parts[1].trim();
                if (!mcName.isEmpty() && !qqId.isEmpty()) {
                    // bindDate 将在 service 层设置
                    bindingsToAdd.add(new PlayerBinding(mcName, qqId, null));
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