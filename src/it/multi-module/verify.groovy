/*
 * Licensed to the Apache Software Foundation (ASF) under one
 * or more contributor license agreements.  See the NOTICE file
 * distributed with this work for additional information
 * regarding copyright ownership.  The ASF licenses this file
 * to you under the Apache License, Version 2.0 (the
 * "License"); you may not use this file except in compliance
 * with the License.  You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */

File mainDependencies = new File(basedir, 'main/target/site/dependencies.html')

// Dependency File Details section should display dep-1.0-SNAPSHOT.jar packaged from previous build (package phase),
// not dep/target/classes from current build (site phase)
assert !mainDependencies.text.contains('<td style="text-align: left;">dep/target/classes</td>')
assert mainDependencies.text.contains('<td style="text-align: left;">dep-1.0-SNAPSHOT.jar</td>')

// <scm> is declared in the root POM only: the root gets the page, the modules that just inherit it do not
assert new File(basedir, 'target/site/scm.html').isFile()
assert !new File(basedir, 'main/target/site/scm.html').exists()
assert !new File(basedir, 'dep/target/site/scm.html').exists()

// no module declares <dependencyManagement>: only the root shows the (inherited) one
assert new File(basedir, 'target/site/dependency-management.html').isFile()
assert !new File(basedir, 'main/target/site/dependency-management.html').exists()

// "About" links the parent: its own site URL when outside the reactor, the module site relatively when inside
assert new File(basedir, 'target/site/index.html').text.contains('href="https://www.apache.org/">The Apache Software Foundation</a>')
assert new File(basedir, 'main/target/site/index.html').text.contains('Parent Project: <a href="../index.html">MPIR IT test for multi-module reports</a>')

// dep has its own index.md: it keeps index.html, "About" moves to about.html
assert new File(basedir, 'dep/target/site/index.html').text.contains('Hand-written Home')
assert new File(basedir, 'dep/target/site/about.html').text.contains('Maven Coordinates')
assert !new File(basedir, 'main/target/site/about.html').exists()
