package com.demo.jvm.basics.serialize;

import com.demo.jvm.basics.serialize.proto.Address;
import com.demo.jvm.basics.serialize.proto.User;

import java.util.Arrays;

/*
 * 前置：本机安装 protoc，PATH 可找到；版本需与 protobuf-java 对齐（当前 4.37.1 ↔ libprotoc 37.x）
 *   macOS: brew install protobuf && protoc --version   # 期望 libprotoc 37.x
 *   Linux: 若仍是 3.12.x，建议升到 37.x，或至少保证 protoc ≤ 运行时（旧 protoc + 新 runtime 通常可编译）
 *
 * proto → Java 由 pom 中 protobuf-maven-plugin（protocExecutable=protoc）在 mvn compile 时生成到
 *   target/generated-sources/protobuf/java
 *
 * 编译并运行（从 jvm/java-basics 目录执行）：
 *   mvn -q compile org.codehaus.mojo:exec-maven-plugin:3.5.0:java -Dexec.mainClass=com.demo.jvm.basics.serialize.ProtobufBasicDemo
 */
public class ProtobufBasicDemo {

    public static void main(String[] args) throws Exception {
        // 1. 使用 Builder 构造不可变对象（Protobuf 生成类没有 public 构造器和 setter）
        Address address = Address.newBuilder()
                .setCity("Shanghai")
                .setStreet("Nanjing Road")
                .build();

        User user = User.newBuilder()
                .setId(1001L)
                .setName("Alice")
                .setEmail("alice@example.com")
                .setActive(true)
                .setSex("F")
                .addTags("vip")
                .addTags("backend")
                .setAddress(address)
                .build();

        // 2. 序列化为二进制字节数组
        byte[] bytes = user.toByteArray();
        System.out.println("=== 序列化结果 ===");
        System.out.println("字节长度: " + bytes.length + " bytes");
        System.out.println("字节内容: " + Arrays.toString(bytes));

        // 3. 反序列化还原对象
        User parsed = User.parseFrom(bytes);
        System.out.println("\n=== 反序列化还原 ===");
        System.out.println("id      = " + parsed.getId());
        System.out.println("name    = " + parsed.getName());
        System.out.println("tags    = " + parsed.getTagsList());
        System.out.println("city    = " + parsed.getAddress().getCity());
        System.out.println("equals? = " + user.equals(parsed));

        // 4. 观察 proto3 未设置字段的默认值（没有 null）
        User emptyUser = User.newBuilder().build();
        System.out.println("\n=== 空消息默认值 ===");
        System.out.println("empty id     = " + emptyUser.getId());
        System.out.println("empty name   = \"" + emptyUser.getName() + "\"");
        System.out.println("empty active = " + emptyUser.getActive());
        System.out.println("empty tags   = " + emptyUser.getTagsList());
        System.out.println("empty bytes  = " + emptyUser.toByteArray().length + " bytes");

        compatibilityDemo();
    }

    private static void compatibilityDemo() throws Exception {
        System.out.println("\n=== V1/V2 字段兼容性 ===");

        // 新版本写入 phone=4，旧版本虽然不认识 field 4，但仍能读取已知字段。
        com.demo.jvm.basics.serialize.proto.compat.v2.User v2User =
                com.demo.jvm.basics.serialize.proto.compat.v2.User.newBuilder()
                        .setId(1001L)
                        .setName("Alice")
                        .setEmail("alice@example.com")
                        .setPhone("13800000000")
                        .build();
        byte[] v2Bytes = v2User.toByteArray();

        com.demo.jvm.basics.serialize.proto.compat.v1.User v1View =
                com.demo.jvm.basics.serialize.proto.compat.v1.User.parseFrom(v2Bytes);
        System.out.println("V2 -> V1: name = " + v1View.getName());
        System.out.println("V2 -> V1: unknown fields = "
                + v1View.getUnknownFields().asMap().keySet());

        // Java Protobuf 运行时会保留未知字段；旧服务转发后，新服务仍能恢复 phone。
        com.demo.jvm.basics.serialize.proto.compat.v2.User restoredV2 =
                com.demo.jvm.basics.serialize.proto.compat.v2.User.parseFrom(v1View.toByteArray());
        System.out.println("V1 转发后 -> V2: phone = " + restoredV2.getPhone());

        // 旧版本没有 phone，新版本读取时得到 proto3 默认值：空字符串。
        com.demo.jvm.basics.serialize.proto.compat.v1.User oldUser =
                com.demo.jvm.basics.serialize.proto.compat.v1.User.newBuilder()
                        .setId(1002L)
                        .setName("Bob")
                        .build();
        com.demo.jvm.basics.serialize.proto.compat.v2.User v2View =
                com.demo.jvm.basics.serialize.proto.compat.v2.User.parseFrom(oldUser.toByteArray());
        System.out.println("V1 -> V2: phone = \"" + v2View.getPhone() + "\"");
    }
}
